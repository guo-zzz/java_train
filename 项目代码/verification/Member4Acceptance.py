#!/usr/bin/env python3
"""成员4清单真实环境验收（MySQL 8 + 可运行 WAR + Redis 不可用降级）。

只在一次性测试数据库上运行：脚本会写入 QA 用户、物品、订单与活动。
依赖：Python 3 标准库、MySQL 命令行客户端、已启动的 campus-loop WAR（配置见环境变量）。

环境变量（默认值对应本机隔离环境）：
  M4_BASE_URL     默认 http://127.0.0.1:18080
  M4_DB_HOST/PORT 默认 127.0.0.1 / 3307
  M4_DB_NAME      默认 campus_loop
  M4_DB_USER/PASSWORD 默认 root / 空密码（验收夹具直接写库；应用使用独立最小权限账号）
  MYSQL_BIN       默认 C:/Program Files/MySQL/MySQL Server 8.0/bin/mysql.exe

测试口令只用于临时验收账号，不是部署凭证。
"""
from __future__ import annotations

import http.cookiejar
import json
import os
import re
import subprocess
import sys
import threading
import time
import traceback
import urllib.parse
import urllib.request
import uuid
from datetime import datetime, timedelta
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
BASE = os.environ.get("M4_BASE_URL", "http://127.0.0.1:18080").rstrip("/")
MYSQL = os.environ.get("MYSQL_BIN", r"C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe")
DB_HOST = os.environ.get("M4_DB_HOST", "127.0.0.1")
DB_PORT = os.environ.get("M4_DB_PORT", "3307")
DB_NAME = os.environ.get("M4_DB_NAME", "campus_loop")
DB_USER = os.environ.get("M4_DB_USER", "root")
DB_PASSWORD = os.environ.get("M4_DB_PASSWORD", "")
QA_PASSWORD = "M4-QA-Pass-2026"
# BCrypt("M4-QA-Pass-2026")，仅用于一次性验收账号。
QA_HASH = "$2a$10$ah1Pae1lnCMd6NyRcPNfAOAXBxfgTRmnFkxfHS.dTGeJV3nk.pGuW"
OUTPUT = Path(os.environ.get("M4_PROBE_OUTPUT", r"D:\dsh\_m4_runtime\probe-output.json"))
FONT_PATH = Path(os.environ.get("M4_FONT_PATH", r"D:\dsh\_m4_runtime\font-live.ttf"))
STORAGE_ROOT = Path(os.environ.get("M4_STORAGE_ROOT", r"D:\dsh\_m4_runtime\storage"))


class Check:
    def __init__(self):
        self.passed = 0
        self.failed = 0

    def ok(self, condition, label, detail=""):
        if condition:
            self.passed += 1
            print(f"  PASS {label}")
        else:
            self.failed += 1
            print(f"  FAIL {label} {detail}")
            raise AssertionError(label + " " + str(detail))

    def eq(self, actual, expected, label):
        self.ok(actual == expected, label, f"expected={expected!r} actual={actual!r}")


check = Check()


def sql(statement, query=False):
    args = [MYSQL, "--default-character-set=utf8mb4", "--protocol=TCP", f"--host={DB_HOST}",
            f"--port={DB_PORT}", f"--user={DB_USER}"]
    if DB_PASSWORD:
        args.append(f"--password={DB_PASSWORD}")
    args.append("--batch")
    args.append("--raw")
    args.append("--skip-column-names")
    args.append(DB_NAME)
    payload = "SET time_zone = '+08:00';\nSET NAMES utf8mb4;\n" + statement
    proc = subprocess.run(args, input=payload, text=True, encoding="utf-8", stdout=subprocess.PIPE,
                          stderr=subprocess.PIPE, check=False)
    if proc.returncode != 0:
        raise RuntimeError(f"MySQL failed ({proc.returncode}): {proc.stderr.strip()}\n{statement[:500]}")
    # Keep trailing empty columns (empty string is a valid value in raw TSV output).
    return proc.stdout.rstrip("\r\n") if query else None


def scalar(statement):
    text = sql(statement, query=True)
    if not text:
        return None
    lines = text.splitlines()
    return lines[-1].split("\t")[0]


def rows(statement):
    text = sql(statement, query=True)
    if not text:
        return []
    return [line.split("\t") for line in text.splitlines()]


def insert(statement):
    return int(sql(statement + "; SELECT LAST_INSERT_ID();", query=True).splitlines()[-1])


def parse_dt(value):
    if value is None:
        return None
    text = str(value).strip().replace("T", " ")
    if len(text) == 16:
        text += ":00"
    return datetime.strptime(text, "%Y-%m-%d %H:%M:%S")


def fmt_dt(dt):
    return dt.strftime("%Y-%m-%d %H:%M:%S")


def new_key(label=""):
    return (label[:12] + "-" if label else "") + uuid.uuid4().hex[:40]


class Client:
    def __init__(self, username=None):
        self.jar = http.cookiejar.CookieJar()
        self.opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(self.jar))
        self.csrf = None
        self.username = None
        if username:
            self.login(username)

    def request(self, method, path, body=None, key=None, headers=None, expect_file=False):
        data = None
        if body is not None:
            data = json.dumps(body, ensure_ascii=False).encode("utf-8")
        req = urllib.request.Request(BASE + path, data=data, method=method)
        if body is not None:
            req.add_header("Content-Type", "application/json; charset=utf-8")
        req.add_header("Accept", "*/*")
        if method not in ("GET", "HEAD"):
            req.add_header("X-CSRF-Token", self.csrf or "")
        if key is not None:
            req.add_header("Idempotency-Key", key)
        for name, value in (headers or {}).items():
            req.add_header(name, value)
        try:
            resp = self.opener.open(req, timeout=35)
        except urllib.error.HTTPError as err:
            raw = err.read()
            ctype = err.headers.get_content_type()
            parsed = json.loads(raw.decode("utf-8")) if ctype.endswith("json") else None
            return {"status": err.code, "type": ctype, "json": parsed, "raw": raw}
        raw = resp.read()
        ctype = resp.headers.get_content_type()
        parsed = None
        if ctype.endswith("json"):
            parsed = json.loads(raw.decode("utf-8"))
        return {"status": resp.status, "type": ctype, "json": parsed, "raw": raw, "headers": dict(resp.headers)}

    def token(self, path="/pages/items"):
        page = self.request("GET", path)
        if page["status"] != 200:
            raise AssertionError(f"GET {path} status={page['status']}")
        text = page["raw"].decode("utf-8", errors="replace")
        found = re.search(r'<meta name="csrf-token" content="([^"]+)"', text)
        if not found:
            raise AssertionError(f"csrf meta missing on {path}")
        self.csrf = found.group(1)
        return self.csrf

    def login(self, username):
        self.token("/pages/login")
        reply = self.request("POST", "/api/login", {"username": username, "password": QA_PASSWORD})
        assert reply["json"] and reply["json"]["code"] == 0, f"login {username} failed: {reply.get('json')}"
        self.username = username
        self.token("/pages/items")
        return reply["json"]["data"]

    def api(self, method, path, body=None, key=None, headers=None):
        reply = self.request(method, path, body, key, headers)
        if reply["type"] not in ("application/json",) and not reply["type"].endswith("+json"):
            raise AssertionError(f"{method} {path} expected JSON, got {reply['type']}")
        if reply["status"] != 200:
            raise AssertionError(f"{method} {path} HTTP {reply['status']}: {reply['raw'][:200]}")
        return reply["json"]

    def get(self, path):
        return self.api("GET", path)

    def post(self, path, body=None, key=None):
        return self.api("POST", path, {} if body is None else body, key)


def code(reply, expected, label):
    check.ok(isinstance(reply, dict) and reply.get("code") == expected, label,
             f"expected code={expected} got={reply}")
    return reply.get("data") if isinstance(reply, dict) else None


def ok(reply, label):
    return code(reply, 0, label)


USERS = {}
CLIENT = {}
CLUBS = {}
COURSES = {}
ITEMS = {}


def setup_fixtures():
    print("\n[SETUP] 创建一次性 QA 用户")
    # club ids from seed order are 1/2, but resolve by name instead of assuming.
    club_green = int(scalar("SELECT id FROM club WHERE name='绿色循环社'"))
    club_help = int(scalar("SELECT id FROM club WHERE name='爱心助学社'"))
    CLUBS.clear()
    CLUBS.update({"green": club_green, "help": club_help})
    COURSES.update({r[0]: int(r[1]) for r in rows("SELECT course_code, id FROM course WHERE is_deleted=0")})
    assert COURSES.get("CS101"), COURSES
    specs = [("m4_admin", "m4admin", "admin", "main", None, 3),
             ("m4_club1", "m4club1", "club", "main", club_green, 3),
             ("m4_club2", "m4club2", "club", "south", club_help, 3)]
    for i in range(1, 13):
        specs.append((f"m4_s{i}", f"m4student{i:02d}", "student", "main" if i % 2 else "south", None, 1))
    specs.append(("m4_unverified", "m4unverified", "student", "main", None, 0))
    for idx, (username, alias, role, campus, club, verified) in enumerate(specs, 1):
        email = f"{username}@qa.example.edu.cn"
        existing = scalar(f"SELECT id FROM user WHERE username='{username}'")
        if existing:
            uid = int(existing)
        else:
            uid = insert(f"""INSERT INTO user(username,public_alias,password_hash,email,role,campus,club_id,verify_status,status,credit_score)
                VALUES ('{username}','{alias}','{QA_HASH}','{email}','{role}','{campus}',{club or 'NULL'},{verified},1,100)""")
        USERS[username] = uid
    for name in ("m4_admin", "m4_club1", "m4_club2") + tuple(f"m4_s{i}" for i in range(1, 13)):
        CLIENT[name] = Client(name)
    CLIENT["m4_unverified"] = Client("m4_unverified")
    CLIENT["guest"] = Client()
    check.ok(len(USERS) == 16, "16 个 QA 账号登录成功")


def new_item(owner="m4_s1", category=11, course="CS101", spec="M4-SPEC", title="QA物品", mode="consign",
             price=50, campus="main", status=1, expect=None, created_at=None):
    owner_id = USERS[owner] if isinstance(owner, str) else owner
    course_id = COURSES[course] if isinstance(course, str) else course
    expect_sql = "'" + expect.replace("'", "''") + "'" if expect else "NULL"
    price_sql = "NULL" if price is None else str(price)
    created_sql = f"'{fmt_dt(created_at)}'" if created_at else "CURRENT_TIMESTAMP"
    return insert(f"""INSERT INTO item(owner_id,category_id,course_id,title,spec_key,condition_level,trade_mode,
        expect_item,price,campus,status,created_at,updated_at,is_deleted)
        VALUES ({owner_id},{category},{course_id or 'NULL'},"{title}","{spec}","like90","{mode}",{expect_sql},{price_sql},
        "{campus}",{status},{created_sql},{created_sql},0)""")


def db_item(item_id):
    r = rows(f"SELECT status,IFNULL(lock_type,''),IFNULL(lock_ref_id,0),IFNULL(is_deleted,0) FROM item WHERE id={item_id}")[0]
    return {"status": int(r[0]), "lockType": r[1], "lockRefId": int(r[2]), "isDeleted": int(r[3])}


def db_donation(donation_id):
    r = rows(f"""SELECT status,item_id,donor_id,club_id,IFNULL(active_item_id,0),IFNULL(reviewer_id,0),
        IFNULL(received_by,0),IFNULL(certificate_status,-1),IFNULL(certificate_no,''),IFNULL(certificate_token_hash,''),
        IFNULL(certificate_path,''),IFNULL(DATE_FORMAT(received_at,'%Y-%m-%d %H:%i:%s'),''),
        IFNULL(departure_item_id,0),IFNULL(audit_remark,'') FROM donation WHERE id={donation_id}""")[0]
    return {"status": int(r[0]), "itemId": int(r[1]), "donorId": int(r[2]), "clubId": int(r[3]), "activeItemId": int(r[4]),
            "reviewerId": int(r[5]), "receivedBy": int(r[6]), "certificateStatus": int(r[7]), "certificateNo": r[8],
            "tokenHash": r[9], "certificatePath": r[10], "receivedAt": r[11], "departureItemId": int(r[12]),
            "remark": r[13]}


def wait_until(predicate, label, timeout=12.0, interval=0.25):
    deadline = time.time() + timeout
    last = None
    while time.time() < deadline:
        last = predicate()
        if last:
            return last
        time.sleep(interval)
    raise AssertionError(f"timeout waiting for {label}; last={last!r}")


def test_donation_application_and_audit():
    print("\n[4.1] 快捐申请、接收范围、社团隔离与撤销")
    s1 = CLIENT["m4_s1"]
    s2 = CLIENT["m4_s2"]
    c1 = CLIENT["m4_club1"]
    c2 = CLIENT["m4_club2"]
    admin = CLIENT["m4_admin"]

    # 4.1 scope: child category 11 of allowed root category 1 is accepted for club green.
    bad_scope_item = new_item("m4_s1", category=2, spec="M4-SCOPE-DENY", title="电子数码不在绿色循环社范围")
    reply = s1.post("/api/donation/apply", {"itemId": bad_scope_item, "clubId": CLUBS["green"]}, new_key())
    code(reply, 2025, "接收范围不符：电子数码被绿色循环社拒绝 2025")
    check.eq(db_item(bad_scope_item)["status"], 1, "范围不符不锁物")
    check.eq(int(scalar(f"SELECT COUNT(*) FROM donation WHERE item_id={bad_scope_item}")), 0, "范围不符不建申请")

    paused_item = new_item("m4_s1", category=11, spec="M4-PAUSED", title="暂停接收测试")
    old_status = int(scalar(f"SELECT status FROM club WHERE id={CLUBS['help']}"))
    sql(f"UPDATE club SET status=0 WHERE id={CLUBS['help']}")
    try:
        reply = s1.post("/api/donation/apply", {"itemId": paused_item, "clubId": CLUBS["help"]}, new_key())
        code(reply, 2025, "社团暂停接收返回 2025")
    finally:
        sql(f"UPDATE club SET status={old_status} WHERE id={CLUBS['help']}")
    check.eq(db_item(paused_item)["status"], 1, "暂停接收不锁物")

    scope_before = scalar(f"SELECT accept_scope FROM club WHERE id={CLUBS['green']}")
    sql(f"UPDATE club SET accept_scope=CONCAT(accept_scope,'（QA临时变更）') WHERE id={CLUBS['green']}")
    try:
        reply = s1.post("/api/donation/apply", {"itemId": paused_item, "clubId": CLUBS["green"]}, new_key())
        code(reply, 2025, "社团范围文本已变、配置摘要不匹配时按 2025 拒绝")
    finally:
        sql(f"UPDATE club SET accept_scope='{scope_before}' WHERE id={CLUBS['green']}")

    # API-117 public club directory with status filter.
    pub = CLIENT["guest"].get("/api/club/list?status=1")
    clubs = ok(pub, "API-117 公开社团目录可用")
    check.ok(any(c["id"] == CLUBS["green"] and c["acceptScope"] == scope_before for c in clubs), "目录返回启用社团与接收范围")

    # API-020: create pending donation, lock item to this application.
    item = new_item("m4_s1", category=11, spec="M4-DONATE-1", title="可捐赠教材")
    key_apply = new_key("apply")
    body_apply = {"itemId": item, "clubId": CLUBS["green"]}
    data = ok(s1.post("/api/donation/apply", body_apply, key_apply), "API-020 接收范围内提交快捐成功")
    donation_id = data["donationId"]
    check.eq(data["status"], 0, "申请初始为待审")
    d = db_donation(donation_id)
    check.ok(d["status"] == 0 and d["certificateStatus"] == 0 and d["certificateNo"] == "" and d["receivedAt"] == "",
             "待审申请无凭证号/入库时间/凭证状态未到出证")
    locked = db_item(item)
    check.ok(locked["status"] == 2 and locked["lockType"] == "donation" and locked["lockRefId"] == donation_id,
             "同事务条件锁物 status=2,lock_type=donation,lock_ref_id=申请ID")
    check.ok(int(scalar(f"SELECT COUNT(*) FROM notify_outbox WHERE event_key LIKE 'donation:apply:{donation_id}:%' AND user_id IN (SELECT id FROM user WHERE club_id={CLUBS['green']} AND status=1)")) >= 1,
             "社团待办 outbox 事件已登记")

    # Idempotent replay and conflict.
    replay = ok(s1.post("/api/donation/apply", body_apply, key_apply), "同键同参重放成功")
    check.eq(replay["donationId"], donation_id, "重放返回原申请ID")
    other_item = new_item("m4_s1", category=11, spec="M4-DONATE-OTHER", title="另一件教材")
    conflict = s1.post("/api/donation/apply", {"itemId": other_item, "clubId": CLUBS["green"]}, key_apply)
    code(conflict, 2028, "同键异参返回 2028")
    code(s1.post("/api/donation/apply", {"itemId": other_item, "clubId": CLUBS["green"]}, None), 1001, "缺少 Idempotency-Key 返回 1001")
    code(s1.post("/api/donation/apply", {"itemId": other_item, "clubId": CLUBS["green"]}, ""), 1001, "空 Idempotency-Key 返回 1001")
    long_key = new_key() + "x" * 40
    check.ok(len(long_key) > 64, "测试键长度>64")
    code(s1.post("/api/donation/apply", {"itemId": other_item, "clubId": CLUBS["green"]}, long_key), 1001, "Idempotency-Key 最长 64")
    reply = s1.post("/api/donation/apply", body_apply, new_key())
    code(reply, 2008, "已占用物品重复申请返回 2008（无论换键）")
    check.eq(int(scalar(f"SELECT COUNT(*) FROM donation WHERE item_id={item}")), 1, "重复申请未生成第二行")

    # Non-owner and non-LIVE are rejected without leaking.
    code(s2.post("/api/donation/apply", {"itemId": other_item, "clubId": CLUBS["green"]}, new_key()), 2008, "非本人物品申请返回 2008")
    pending_item = new_item("m4_s1", category=11, spec="M4-PENDING", title="待审物品", status=0)
    code(s1.post("/api/donation/apply", {"itemId": pending_item, "clubId": CLUBS["green"]}, new_key()), 2008, "非在售物品申请返回 2008")
    unverified = CLIENT["m4_unverified"]
    code(unverified.post("/api/donation/apply", {"itemId": other_item, "clubId": CLUBS["green"]}, new_key()), 1003, "未认证学生不能申请")
    code(c1.post("/api/donation/apply", {"itemId": other_item, "clubId": CLUBS["green"]}, new_key()), 1003, "社团账号不能提交学生申请")

    # API-021 scoped list: student own, club own club, admin all; role param cannot elevate.
    own = ok(s1.get("/api/donation/list?page=1&pageSize=10&role=admin"), "学生快捐列表")
    check.ok(all(x["donationId"] != 0 for x in own["list"]) and any(x["donationId"] == donation_id for x in own["list"]), "学生能看到本人申请")
    other_student = ok(s2.get("/api/donation/list?page=1&pageSize=100&role=admin"), "另一学生列表")
    check.ok(all(x["donationId"] != donation_id for x in other_student["list"]), "role=admin 参数不能看他人申请")
    club1_list = ok(c1.get("/api/donation/list?page=1&pageSize=100"), "本社团待办列表")
    check.ok(any(x["donationId"] == donation_id for x in club1_list["list"]), "所属社团能看到申请")
    club2_list = ok(c2.get("/api/donation/list?page=1&pageSize=100"), "另一社团列表")
    check.ok(all(x["donationId"] != donation_id for x in club2_list["list"]), "跨社团列表隔离")
    admin_list = ok(admin.get("/api/donation/list?page=1&pageSize=100"), "管理员全量列表")
    check.ok(any(x["donationId"] == donation_id for x in admin_list["list"]), "管理员可查看全部")
    code(s1.get("/api/donation/list?page=1&pageSize=1000"), 0, "pageSize>100 被限制为100仍成功")
    code(s1.get("/api/donation/list?status=9"), 1001, "非法 status 返回1001")

    # API-022 cross-club isolation and validation.
    code(c2.post("/api/donation/audit", {"donationId": donation_id, "pass": True}, new_key()), 1003, "跨社团审核拒绝1003")
    check.eq(db_donation(donation_id)["status"], 0, "跨社团审核不改变状态")
    code(s2.post("/api/donation/audit", {"donationId": donation_id, "pass": True}, new_key()), 1003, "学生不能审核")
    code(c1.post("/api/donation/audit", {"donationId": donation_id, "pass": False, "remark": "  "}, new_key()), 1001, "拒收空白原因返回1001")
    c2_get = c2.get(f"/api/donation/certificate/{donation_id}")
    check.eq(c2_get["code"], 1003, "跨社团不能下载凭证")

    # Club approval only moves to receiving; no certificate can be issued before receipt.
    approved = ok(c1.post("/api/donation/audit", {"donationId": donation_id, "pass": True}, new_key()), "所属社团审核通过")
    check.eq(approved["status"], 1, "审核通过只进入待收货 status=1")
    check.ok("certificateNo" not in approved, "审核响应不返回凭证号")
    d = db_donation(donation_id)
    check.ok(d["status"] == 1 and d["certificateNo"] == "" and d["certificateStatus"] == 0 and d["receivedAt"] == "",
             "通过未入库：无入库时间、无凭证号、未进入出证")
    check.eq(db_item(item)["status"], 2, "审核通过保持物品占用")
    # A fresh application to test reject and cancel release only own lock.
    item2 = new_item("m4_s1", category=11, spec="M4-REJECT", title="将被拒收的教材")
    d2 = ok(s1.post("/api/donation/apply", {"itemId": item2, "clubId": CLUBS["green"]}, new_key()), "第二件申请提交成功")["donationId"]
    code(c1.post("/api/donation/audit", {"donationId": d2, "pass": False}, new_key()), 1001, "拒收未填原因返回1001")
    rejected = ok(c1.post("/api/donation/audit", {"donationId": d2, "pass": False, "remark": "破损严重，不符合接收条件"}, new_key()), "所属社团填写原因拒收")
    check.eq(rejected["status"], 3, "拒收后 status=3")
    d2row = db_donation(d2)
    check.ok(d2row["status"] == 3 and d2row["activeItemId"] == 0 and d2row["remark"] == "破损严重，不符合接收条件", "拒收 active_item_id 置空并记录原因")
    it2 = db_item(item2)
    check.ok(it2["status"] == 1 and it2["lockType"] == "" and it2["lockRefId"] == 0, "拒收只释放本申请占用，物品回到在售")
    check.eq(db_item(item)["status"], 2, "拒收另一申请不释放其他物品/申请占用")
    check.eq(db_donation(donation_id)["status"], 1, "另一申请状态不受影响")
    notify_count = int(scalar(f"SELECT COUNT(*) FROM notify_outbox WHERE event_key='donation:reject:{d2}:{USERS['m4_s1']}' AND user_id={USERS['m4_s1']}"))
    check.eq(notify_count, 1, "拒收给捐赠人本人登记唯一的通知 outbox")
    code(c1.post("/api/donation/audit", {"donationId": d2, "pass": True}, new_key()), 2005, "已拒收申请不能再次审核")

    # Donor cancels a pending application; another user cannot cancel it.
    item3 = new_item("m4_s1", category=11, spec="M4-CANCEL-PENDING", title="待审撤销教材")
    d3 = ok(s1.post("/api/donation/apply", {"itemId": item3, "clubId": CLUBS["green"]}, new_key()), "第三件申请提交成功")["donationId"]
    code(s2.post("/api/donation/cancel", {"donationId": d3}, new_key()), 1003, "他人不能撤销申请")
    cancelled = ok(s1.post("/api/donation/cancel", {"donationId": d3, "reason": "本人暂不捐了"}, new_key()), "捐赠人撤销待审申请")
    check.eq(cancelled["status"], 4, "撤销后 status=4")
    check.ok(db_donation(d3)["activeItemId"] == 0, "撤销 active_item_id 置空")
    check.ok(db_item(item3)["status"] == 1 and db_item(item3)["lockType"] == "", "撤销释放本申请占用")
    check.eq(db_item(item)["status"], 2, "撤销不释放其他申请物品")
    code(s1.post("/api/donation/cancel", {"donationId": d3}, new_key()), 2005, "已撤销申请不能重复撤销")
    # Cancel an approved-but-not-received donation.
    item4 = new_item("m4_s1", category=11, spec="M4-CANCEL-RECEIVING", title="待收货撤销教材")
    d4 = ok(s1.post("/api/donation/apply", {"itemId": item4, "clubId": CLUBS["green"]}, new_key()), "第四件申请提交成功")["donationId"]
    ok(c1.post("/api/donation/audit", {"donationId": d4, "pass": True}, new_key()), "第四件审核通过待收货")
    check.eq(db_item(item4)["status"], 2, "待收货仍锁定")
    cancelled4 = ok(s1.post("/api/donation/cancel", {"donationId": d4}, new_key()), "未入库的待收货申请可撤销")
    check.ok(cancelled4["status"] == 4 and db_item(item4)["status"] == 1 and db_item(item4)["lockType"] == "",
             "待收货撤销后释放物品")

    # Approval without receipt must not allow certificate download.
    item5 = new_item("m4_s1", category=11, spec="M4-APPROVED-ONLY", title="通过未入库不能出证")
    d5 = ok(s1.post("/api/donation/apply", {"itemId": item5, "clubId": CLUBS["green"]}, new_key()), "第五件申请提交成功")["donationId"]
    ok(c1.post("/api/donation/audit", {"donationId": d5, "pass": True}, new_key()), "第五件审核通过不收货")
    cert_try = s1.request("GET", f"/api/donation/certificate/{d5}")
    check.ok(cert_try["type"] == "application/json" and cert_try["json"]["code"] == 2020, "通过未入库下载凭证按 JSON 2020 拒绝", cert_try.get("json"))
    # Leave d5 approved-only; it proves pending ledger exclusion too.

    return {"donation": donation_id, "item": item, "approved_only": d5, "approved_item": item5}


def test_receipt_certificate_and_ledger(state):
    print("\n[4.2] 实际收货、PDF 失败重试、凭证鉴权/验真、台账导出一致性")
    from io import BytesIO
    from openpyxl import load_workbook
    from pypdf import PdfReader

    s1 = CLIENT["m4_s1"]
    s2 = CLIENT["m4_s2"]
    c1 = CLIENT["m4_club1"]
    c2 = CLIENT["m4_club2"]
    admin = CLIENT["m4_admin"]
    donor = state["donation"]
    item = state["item"]
    before = db_donation(donor)
    check.ok(before["status"] == 1 and before["certificateNo"] == "", "待收货申请仍无凭证号")

    # Simulate PDF generator failure by hiding the configured font temporarily.
    font_off = FONT_PATH.with_name("font-off.ttf")
    check.ok(FONT_PATH.is_file(), "验收中文字体存在")
    os.replace(FONT_PATH, font_off)
    key_receive = new_key("receive")
    try:
        reply = c1.post("/api/donation/receive", {"donationId": donor}, key_receive)
        received = ok(reply, "所属社团实际收货登记成功")
        check.eq(received["status"], 2, "收货后状态为已入库")
        check.eq(received["certificateStatus"], 1, "收货响应返回凭证生成中")
        first = db_donation(donor)
        check.ok(first["status"] == 2 and first["certificateStatus"] in (1, 3) and first["certificateNo"].startswith("D")
                 and len(first["certificateNo"]) == 31, "入库后分配凭证号并进入待生成/失败态")
        check.ok(len(first["tokenHash"]) == 64 and first["tokenHash"] != first["certificateNo"], "验真令牌只存摘要")
        check.ok(first["receivedBy"] == USERS["m4_club1"] and first["reviewerId"] == USERS["m4_club1"] and first["receivedAt"] != "",
                 "实际收货登记 received_by/received_at")
        it = db_item(item)
        check.ok(it["status"] == 3 and it["lockType"] == "" and it["lockRefId"] == 0, "入库后物品完成并释放占用")
        cert_no = first["certificateNo"]
        # Cron attempts generation once a second; font is absent, so it must settle on FAILED(3).
        wait_until(lambda: db_donation(donor)["certificateStatus"] == 3, "PDF 生成失败状态3")
        failed = db_donation(donor)
        check.ok(failed["status"] == 2 and failed["certificateNo"] == cert_no and failed["certificatePath"] == "",
                 "PDF 失败仍保留入库事实、原凭证号、无半成品路径")
        for who, cli in (("捐赠人", s1), ("所属社团", c1), ("管理员", admin)):
            res = cli.api("GET", f"/api/donation/certificate/{donor}")
            check.ok(res.get("code") == 3003, f"生成失败时{who}下载返回 JSON 3003", res)
        code(CLIENT["guest"].get(f"/api/donation/certificate/verify?certificateNo={cert_no}"), 2020,
             "PDF 尚未可用时凭证验真返回 2020")
        # Different-key duplicate receive while FAILED must not allocate a second voucher or ledger row.
        again = ok(c1.post("/api/donation/receive", {"donationId": donor}, new_key()), "生成失败期间重复收货仍返回原入库")
        check.eq(again["donationId"], donor, "重复收货返回同一申请")
        check.eq(db_donation(donor)["certificateNo"], cert_no, "重复收货不更换凭证号")
    finally:
        if font_off.exists() and not FONT_PATH.exists():
            os.replace(font_off, FONT_PATH)

    # Restore font: the scheduled retry must succeed with the same number and make the PDF downloadable.
    wait_until(lambda: db_donation(donor)["certificateStatus"] == 2, "PDF 重试成功", timeout=20)
    ready = db_donation(donor)
    check.ok(ready["status"] == 2 and ready["certificateNo"] == cert_no and ready["certificatePath"] != "",
             "恢复字体后按原凭证号重试成功，凭证可用")
    relative = ready["certificatePath"].replace("\\", "/")
    candidates = [STORAGE_ROOT / relative, STORAGE_ROOT / "certificate" / relative]
    actual_pdf = next((p for p in candidates if p.is_file()), None)
    check.ok(actual_pdf is not None and actual_pdf.stat().st_size > 1000, "生成的 PDF 文件位于受控凭证目录")
    if actual_pdf is not None:
        os.replace(FONT_PATH, font_off)
    # The first PDF is already stored; retry/hiding font again should not change path when status=2.
    if actual_pdf is not None and font_off.exists():
        try:
            # Another different-key receive after success returns same single receipt.
            again = ok(c1.post("/api/donation/receive", {"donationId": donor}, new_key()), "已入库后不同幂等键再次收货幂等返回")
            check.ok(again["donationId"] == donor and again["status"] == 2, "重复收货只返回同一入库结果")
            check.eq(db_donation(donor)["certificateNo"], cert_no, "已出证后重复收货凭证号不变")
            check.eq(ready["certificatePath"], db_donation(donor)["certificatePath"], "已生成凭证路径不被重复收货改写")
            check.eq(int(scalar(f"SELECT COUNT(*) FROM donation WHERE item_id={item}")), 1, "同一物品只有一笔捐赠/台账")
        finally:
            if font_off.exists() and not FONT_PATH.exists():
                os.replace(font_off, FONT_PATH)

    replay = ok(c1.post("/api/donation/receive", {"donationId": donor}, key_receive), "收货同键同参重放成功")
    check.eq(replay["donationId"], donor, "收货同键重放返回原申请")

    # Download authorisation and PDF contents.
    allowed_pdf = {}
    for who, cli in (("捐赠人", s1), ("所属社团", c1), ("管理员", admin)):
        got = cli.request("GET", f"/api/donation/certificate/{donor}")
        check.ok(got["status"] == 200 and got["type"] == "application/pdf" and got["raw"][:5] == b"%PDF-",
                 f"{who}可下载 application/pdf 凭证", {k: got.get(k) for k in ("status", "type")})
        allowed_pdf[who] = got["raw"]
    other_club = c2.api("GET", f"/api/donation/certificate/{donor}")
    check.ok(other_club.get("code") == 1003, "跨社团下载凭证被拒绝1003")
    other_student = s2.request("GET", f"/api/donation/certificate/{donor}")
    check.ok(other_student["type"] == "application/json" and other_student["json"]["code"] == 1003, "非捐赠人学生下载凭证被拒绝1003")
    guest = CLIENT["guest"].api("GET", f"/api/donation/certificate/{donor}")
    check.eq(guest.get("code"), 1002, "未登录下载凭证返回1002")
    pdf_bytes = allowed_pdf["捐赠人"]
    reader = PdfReader(BytesIO(pdf_bytes))
    text = "\n".join((page.extract_text() or "") for page in reader.pages)
    check.ok(len(reader.pages) >= 1 and "公益捐赠入库凭证" in text and "验真码" in text,
             "PDF 已嵌入中文并提取出凭证标题与验真码")
    check.ok(cert_no in text, "PDF 上印有与数据库一致的凭证号")
    token_match = re.search(r"D[0-9a-f]{30}\.[A-Za-z0-9_-]{20,}", text)
    check.ok(token_match is not None, "从 PDF 提取出验真令牌")
    token = token_match.group(0) if token_match else ""
    guest_client = CLIENT["guest"]
    by_token = ok(guest_client.get("/api/donation/certificate/verify?token=" + urllib.parse.quote(token)), "公开验真：PDF 令牌有效")
    check.ok(by_token.get("valid") is True and by_token.get("certificateNo") == cert_no and set(by_token) == {"valid", "certificateNo"},
             "令牌验真仅返回必要事实 valid/certificateNo（无捐赠人信息）")
    by_no = ok(guest_client.get("/api/donation/certificate/verify?certificateNo=" + urllib.parse.quote(cert_no)), "公开验真：凭证号查询有效")
    check.ok(by_no.get("valid") is True and by_no.get("certificateNo") == cert_no, "凭证号验真返回有效与同一凭证号")
    code(guest_client.get("/api/donation/certificate/verify?token=invalid-token"), 2020, "无效验真令牌返回2020")
    code(guest_client.get("/api/donation/certificate/verify?certificateNo=NOT-A-CERT"), 2020, "不存在凭证号验真返回2020")
    code(guest_client.get(f"/api/donation/certificate/verify?token={urllib.parse.quote(token)}&certificateNo={cert_no}"), 1001,
         "token 与 certificateNo 同时提交返回1001")
    code(guest_client.get("/api/donation/certificate/verify"), 1001, "验真两个参数都不传返回1001")
    check.ok(token not in sql(f"SELECT certificate_token_hash FROM donation WHERE id={donor}", query=True), "数据库不保存完整验真令牌明文")

    # Second completed donation at the other club for cross-club ledger tests.
    item2 = new_item("m4_s2", category=4, campus="south", spec="M4-DONATE-HELP", title="爱心助学社接收的文体用品")
    d2 = ok(s2.post("/api/donation/apply", {"itemId": item2, "clubId": CLUBS["help"]}, new_key()), "南校区学生向爱心助学社申请")["donationId"]
    ok(c2.post("/api/donation/audit", {"donationId": d2, "pass": True}, new_key()), "爱心助学社审核通过")
    received2 = ok(c2.post("/api/donation/receive", {"donationId": d2}, new_key()), "爱心助学社实际收货")
    check.eq(received2["status"], 2, "第二社团入库成功")
    wait_until(lambda: db_donation(d2)["certificateStatus"] == 2, "第二张凭证生成", timeout=20)
    cert2 = db_donation(d2)["certificateNo"]
    check.ok(cert2.startswith("D") and cert2 != cert_no, "不同入库生成不同凭证号")
    code(s1.post("/api/donation/cancel", {"donationId": donor}, new_key()), 2005, "已入库申请不可撤销")
    code(c1.post("/api/donation/audit", {"donationId": donor, "pass": False, "remark": "x"}, new_key()), 2005, "已入库申请不可再审")
    check.eq(db_item(item)["status"], 3, "已入库物品保持完成状态")

    today = datetime.now().strftime("%Y-%m-%d")
    xlsx_type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

    def ledger_rows(org, club=None):
        query = urllib.parse.urlencode({"from": today, "to": today, **({"clubId": club} if club is not None else {})})
        got = org.request("GET", "/api/donation/ledger/export?" + query)
        check.ok(got["status"] == 200 and got["type"] == xlsx_type and got["raw"][:2] == b"PK", f"台账导出返回 XLSX 文件流 {query}")
        wb = load_workbook(BytesIO(got["raw"]), read_only=True, data_only=True)
        check.eq(wb.sheetnames, ["捐赠台账"], "台账工作表名称")
        data = list(wb.active.iter_rows(values_only=True))
        wb.close()
        check.eq(list(data[0]), ["申请编号", "物品", "接收社团", "凭证编号", "台账号", "入库时间"], "台账表头字段")
        return data[1:]

    def db_ledger(club=None):
        where = "AND d.club_id=" + str(club) if club is not None else ""
        return [(int(r[0]), r[1], r[2], r[3], r[4], r[5]) for r in rows(f"""SELECT d.id,i.title,c.name,d.certificate_no,d.warehouse_ref,
            DATE_FORMAT(d.received_at,'%Y-%m-%d %H:%i:%s') FROM donation d JOIN item i ON i.id=d.item_id JOIN club c ON c.id=d.club_id
            WHERE d.is_deleted=0 AND d.status=2 AND d.received_at >= '{today} 00:00:00'
              AND d.received_at < DATE_ADD('{today} 00:00:00',INTERVAL 1 DAY) {where} ORDER BY d.id""")]

    def normalized(exported):
        out = []
        for r in exported:
            vals = list(r)
            if isinstance(vals[0], float) and vals[0].is_integer():
                vals[0] = int(vals[0])
            out.append(tuple(str(v) if v is not None else "" for v in vals))
        return out

    def normalized_db(items):
        return [tuple(str(v) for v in row) for row in items]

    club1_rows = ledger_rows(c1)
    db_club1 = db_ledger(CLUBS["green"])
    check.ok(normalized(club1_rows) == normalized_db(db_club1), "社团1导出台账与数据库逐行逐列一致", {"api": normalized(club1_rows), "db": normalized_db(db_club1)})
    check.ok(all(int(r[0]) == donor for r in normalized(club1_rows)) and len(club1_rows) >= 1, "社团1台账只包含本社团已入库记录（不含待收货/另一社团）")
    club2_rows = ledger_rows(c2)
    check.ok(normalized(club2_rows) == normalized_db(db_ledger(CLUBS["help"])) and all(int(r[0]) == d2 for r in normalized(club2_rows)),
             "社团2台账只包含本社团记录且与数据库一致")
    admin_all = ledger_rows(admin)
    check.ok(normalized(admin_all) == normalized_db(db_ledger(None)) and any(int(r[0]) == d2 for r in normalized(admin_all))
             and any(int(r[0]) == donor for r in normalized(admin_all)), "管理员全量台账与数据库一致，含已入库的五号/二社团申请")
    admin_club1 = ledger_rows(admin, CLUBS["green"])
    check.ok(normalized(admin_club1) == normalized_db(db_ledger(CLUBS["green"])), "管理员按 clubId 过滤台账一致")
    code(c1.get(f"/api/donation/ledger/export?from={today}&to={today}&clubId={CLUBS['help']}"), 1003, "社团跨社团导出被拒绝1003")
    code(s1.get(f"/api/donation/ledger/export?from={today}&to={today}"), 1003, "学生不能导出台账")
    code(c1.get("/api/donation/ledger/export?from=2026-12-20&to=2026-12-19&clubId=1"), 1001, "台账日期倒置返回1001")
    check.ok(int(scalar("SELECT COUNT(*) FROM oper_log WHERE operation='export.ledger'")) >= 4, "每次成功台账导出保留审计记录")
    return {**state, "donation2": d2, "item2": item2, "certNo": cert_no, "certNo2": cert2, "pdfToken": token}


def test_activity(state):
    print("\n[4.5] 换物集市与活动：权限、容量并发、重复报名、编辑/结束、真实成交统计")
    admin = CLIENT["m4_admin"]
    c1 = CLIENT["m4_club1"]
    c2 = CLIENT["m4_club2"]
    s1, s2, s3, s4 = CLIENT["m4_s1"], CLIENT["m4_s2"], CLIENT["m4_s3"], CLIENT["m4_s4"]
    now = datetime.now().replace(microsecond=0)
    start, end = now + timedelta(days=1), now + timedelta(days=2)
    base = {"title": "绿色循环社换物集市", "campus": "main", "location": "图书馆一楼大厅",
            "startAt": fmt_dt(start), "endAt": fmt_dt(end), "quota": 3, "description": "带一本旧书来换一本好书。"}
    # Validation before creation.
    code(s1.post("/api/activity/publish", {**base, "title": "学生不能发布"}, new_key()), 1003, "学生不能发布活动1003")
    code(c1.post("/api/activity/publish", base, None), 1001, "发布活动缺少幂等键1001")
    code(c1.post("/api/activity/publish", {**base, "endAt": base["startAt"]}, new_key()), 1001, "结束时间不晚于开始时间1001")
    code(c1.post("/api/activity/publish", {**base, "campus": "no-such-campus"}, new_key()), 1001, "非法校区1001")
    code(c1.post("/api/activity/publish", {**base, "quota": 0}, new_key()), 1001, "名额非正数1001")
    key_pub = new_key("activity-pub")
    created = ok(c1.post("/api/activity/publish", base, key_pub), "所属社团发布活动成功")
    aid = created["activityId"]
    check.ok(created["status"] == 1 and created["joinedCount"] == 0 and created["participantCount"] == 0
             and created["completeCount"] == 0 and created["quota"] == 3 and created["title"] == base["title"],
             "新活动为报名中，已报名/参与/成交均为0")
    row = rows(f"SELECT creator_id,club_id,campus,location,status,quota,joined_count,description FROM activity WHERE id={aid}")[0]
    check.ok(int(row[0]) == USERS["m4_club1"] and int(row[1]) == CLUBS["green"] and row[2] == "main" and row[4] == "1",
             "社团发布落库 creator_id/club_id/status 正确")
    replay = ok(c1.post("/api/activity/publish", base, key_pub), "发布同键同参重放")
    check.eq(replay["activityId"], aid, "发布重放返回原活动ID")
    check.eq(int(scalar(f"SELECT COUNT(*) FROM activity WHERE title='{base['title']}'")), 1, "发布重放不新增活动")
    code(c1.post("/api/activity/publish", {**base, "quota": 9}, key_pub), 2028, "发布同键异参返回2028")
    code(c1.post("/api/activity/publish", {**base, "title": "   "}, new_key()), 1001, "发布标题空白1001")
    admin_act = ok(admin.post("/api/activity/publish", {**base, "title": "管理员发布旧书交换", "quota": 2}, new_key()), "管理员发布公共活动")
    aid_admin = admin_act["activityId"]
    check.ok(int(scalar(f"SELECT IFNULL(club_id,0) FROM activity WHERE id={aid_admin}")) == 0
             and int(scalar(f"SELECT creator_id FROM activity WHERE id={aid_admin}")) == USERS["m4_admin"], "管理员活动归属社团为空")

    # Public list / detail with real session optional myJoinStatus.
    listing = ok(CLIENT["guest"].get("/api/activity/list?campus=main&status=1&page=1&pageSize=1"), "公开活动列表分页与筛选")
    check.ok(len(listing["list"]) == 1 and listing["page"] == 1 and listing["pageSize"] == 1 and listing["pages"] >= 2
             and listing["total"] >= 2, "活动分页字段正确且总数包含两个活动")
    big = ok(CLIENT["guest"].get("/api/activity/list?page=1&pageSize=1000"), "活动列表 pageSize 超限被截断")
    check.eq(big["pageSize"], 100, "pageSize 上限100")
    code(CLIENT["guest"].get("/api/activity/list?status=9"), 1001, "非法活动状态返回1001")
    code(CLIENT["guest"].get("/api/activity/list?campus=bad"), 1001, "非法活动校区返回1001")
    detail_guest = ok(CLIENT["guest"].get(f"/api/activity/detail?activityId={aid}"), "未登录公开查看活动详情")
    check.ok(detail_guest["activityId"] == aid and detail_guest["title"] == base["title"] and detail_guest["description"] == base["description"]
             and detail_guest["campus"] == "main" and detail_guest["location"] == base["location"]
             and detail_guest["startAt"] == base["startAt"] and detail_guest["endAt"] == base["endAt"]
             and detail_guest["quota"] == 3 and detail_guest["joinedCount"] == 0 and detail_guest["status"] == 1,
             "详情返回活动字段与说明")
    check.ok(detail_guest["items"] == [] and detail_guest["myJoinStatus"] is None, "未登录 myJoinStatus 为空、无物品")
    code(CLIENT["guest"].get("/api/activity/detail?activityId=999999"), 1006, "不存在的活动详情1006")
    code(CLIENT["guest"].get("/api/activity/detail?activityId=0"), 1001, "非法活动ID返回1001")

    # Join validation and item association.
    code(CLIENT["m4_unverified"].post("/api/activity/join", {"activityId": aid}, new_key()), 1003, "未认证学生不能报名")
    code(admin.post("/api/activity/join", {"activityId": aid}, new_key()), 1003, "管理员不能以学生身份报名")
    item_s2 = new_item("m4_s2", spec="M4-ACT-OTHER", title="他人的可用物品")
    code(s1.post("/api/activity/join", {"activityId": aid, "itemId": item_s2}, new_key()), 2005, "不能关联他人名下物品2005")
    locked_item = new_item("m4_s1", spec="M4-ACT-LOCKED", title="已锁定不可报名物品")
    sql(f"UPDATE item SET status=2,lock_type='order',lock_ref_id=77 WHERE id={locked_item}")
    code(s1.post("/api/activity/join", {"activityId": aid, "itemId": locked_item}, new_key()), 2005, "不能关联已锁定物品2005")
    deleted_item = new_item("m4_s1", spec="M4-ACT-DELETED", title="已删除物品")
    sql(f"UPDATE item SET is_deleted=1 WHERE id={deleted_item}")
    code(s1.post("/api/activity/join", {"activityId": aid, "itemId": deleted_item}, new_key()), 2005, "不能关联已删除物品2005")
    code(s1.post("/api/activity/join", {"activityId": 999999}, new_key()), 1006, "不存在活动报名1006")
    check.eq(int(scalar(f"SELECT joined_count FROM activity WHERE id={aid}")), 0, "无效报名均不占名额")
    item_a = new_item("m4_s1", spec="M4-ACT-A", title="参与交换的教材A")
    key_join = new_key("join")
    first = ok(s1.post("/api/activity/join", {"activityId": aid, "itemId": item_a}, key_join), "学生1携带本人可用物品报名成功")
    check.ok(first["status"] == 1 and first["remaining"] == 2 and first["joinId"] > 0, "报名返回 joinId/status/remaining")
    check.eq(int(scalar(f"SELECT joined_count FROM activity WHERE id={aid}")), 1, "报名事务原子增加 joined_count")
    check.eq(db_item(item_a)["status"], 1, "报名不锁定关联物品，只建立关联")
    check.eq(db_item(item_a)["lockType"], "", "报名后物品仍无锁")
    detail_s1 = ok(s1.get(f"/api/activity/detail?activityId={aid}"), "登录学生查看详情")
    check.eq(detail_s1["myJoinStatus"], 1, "本人详情 myJoinStatus=1")
    check.ok([x["itemId"] for x in detail_s1["items"]] == [item_a] and detail_s1["items"][0]["title"] == "参与交换的教材A",
             "详情 items 含关联物品摘要")
    check.ok(ok(s2.get(f"/api/activity/detail?activityId={aid}"), "另一登录学生查看详情")["myJoinStatus"] is None, "他人 myJoinStatus 为空，不串号")
    code(s1.post("/api/activity/join", {"activityId": aid, "itemId": item_a}, new_key()), 2015, "已有有效报名再次报名返回2015")
    check.eq(int(scalar(f"SELECT joined_count FROM activity WHERE id={aid}")), 1, "重复报名不再占名额")
    replay_join = ok(s1.post("/api/activity/join", {"activityId": aid, "itemId": item_a}, key_join), "报名同键同参重放")
    check.ok(replay_join["joinId"] == first["joinId"] and replay_join["remaining"] == 2 and replay_join["status"] == 1,
             "报名重放返回原 joinId/status/remaining")
    check.eq(int(scalar(f"SELECT joined_count FROM activity WHERE id={aid}")), 1, "幂等重放不重复占名额")
    code(s1.post("/api/activity/join", {"activityId": aid, "itemId": item_s2}, key_join), 2028, "报名同键异参返回2028")
    item_b = new_item("m4_s2", spec="M4-ACT-B", title="参与交换的教材B")
    item_c = new_item("m4_s3", spec="M4-ACT-C", title="参与交换的教材C")
    check.eq(ok(s2.post("/api/activity/join", {"activityId": aid, "itemId": item_b}, new_key()), "学生2报名")["remaining"], 1, "剩余名额递减为1")
    last = ok(s3.post("/api/activity/join", {"activityId": aid, "itemId": item_c}, new_key()), "学生3占据最后一个名额")
    check.eq(last["remaining"], 0, "最后名额报名后 remaining=0")
    code(s4.post("/api/activity/join", {"activityId": aid}, new_key()), 2014, "名额满后报名返回2014")
    check.eq(int(scalar(f"SELECT joined_count FROM activity WHERE id={aid}")), 3, "满额拒绝不加 joined_count")
    check.eq(int(scalar(f"SELECT COUNT(*) FROM activity_join WHERE activity_id={aid} AND is_deleted=0")), 3, "满额拒绝不插报名行")
    detail_s1 = ok(s1.get(f"/api/activity/detail?activityId={aid}"), "多人报名后查看物品专区")
    check.ok([x["itemId"] for x in detail_s1["items"]] == [item_a, item_b, item_c], "详情 items 按有效报名列出三件物品")
    guest_after = ok(CLIENT["guest"].get(f"/api/activity/detail?activityId={aid}"), "报名后未登录仍公开浏览")
    check.ok(guest_after["myJoinStatus"] is None and len(guest_after["items"]) == 3 and guest_after["joinedCount"] == 3, "公开详情不泄露任何人的报名状态")

    # Update authorization, quota floor, idempotency.
    code(c2.post("/api/activity/update", {"activityId": aid, "title": "越权修改"}, new_key()), 1003, "非所属社团修改活动1003")
    code(c2.post("/api/activity/end", {"activityId": aid}, new_key()), 1003, "非所属社团结束活动1003")
    code(s1.post("/api/activity/update", {"activityId": aid, "title": "学生修改"}, new_key()), 1003, "学生不能修改活动")
    code(c1.post("/api/activity/update", {"activityId": aid, "quota": 2}, new_key()), 2005, "名额不能缩到有效报名数3以下")
    check.eq(int(scalar(f"SELECT quota FROM activity WHERE id={aid}")), 3, "缩容失败数据库名额不变")
    upd_key = new_key("activity-upd")
    upd_body = {"activityId": aid, "title": "绿色循环社换物集市（更新）", "location": "第二食堂门口", "quota": 5, "description": "新增摊位。"}
    updated = ok(c1.post("/api/activity/update", upd_body, upd_key), "所属社团编辑活动并扩容")
    check.ok(updated["title"] == upd_body["title"] and updated["location"] == upd_body["location"] and updated["quota"] == 5
             and updated["joinedCount"] == 3 and updated["status"] == 1, "编辑保留未传字段并返回更新结果")
    udetail = ok(CLIENT["guest"].get(f"/api/activity/detail?activityId={aid}"), "编辑后公开详情")
    check.ok(udetail["description"] == "新增摊位。" and udetail["campus"] == "main" and udetail["startAt"] == base["startAt"]
             and udetail["endAt"] == base["endAt"] and udetail["quota"] == 5, "编辑后原校区/时间保留、说明更新")
    replay_u = ok(c1.post("/api/activity/update", upd_body, upd_key), "编辑同键同参重放")
    check.eq(replay_u["quota"], 5, "编辑重放返回原结果")
    code(c1.post("/api/activity/update", {**upd_body, "quota": 4}, upd_key), 2028, "编辑同键异参2028")
    code(c1.post("/api/activity/update", {"activityId": aid}, new_key()), 1001, "编辑未提供任何字段返回1001")
    code(c1.post("/api/activity/update", {"activityId": aid, "startAt": fmt_dt(end + timedelta(days=1))}, new_key()), 1001, "编辑后时间关系非法1001")
    check.eq(ok(CLIENT["m4_s4"].post("/api/activity/join", {"activityId": aid}, new_key()), "扩容后学生4可报名")["remaining"], 1, "扩容后新名额可用且余量正确")
    check.eq(int(scalar(f"SELECT joined_count FROM activity WHERE id={aid}")), 4, "新增报名后 joined_count=4")
    # Cancelled-row reactivation semantics (cancellation HTTP route intentionally not defined by contract).
    sql(f"UPDATE activity_join SET status=0 WHERE activity_id={aid} AND user_id={USERS['m4_s4']}")
    sql(f"UPDATE activity SET joined_count=joined_count-1 WHERE id={aid}")
    rejoined = ok(CLIENT["m4_s5"].post("/api/activity/join", {"activityId": aid}, new_key()), "空出名额后另一人可报名（取消状态仅作内部行级验证）")
    check.eq(rejoined["remaining"], 1, "取消释放一个名额后报名 remaining=1")
    old_join_id = int(scalar(f"SELECT id FROM activity_join WHERE activity_id={aid} AND user_id={USERS['m4_s4']}"))
    again4 = ok(CLIENT["m4_s4"].post("/api/activity/join", {"activityId": aid}, new_key()), "复用已取消行恢复有效报名")
    check.eq(again4["joinId"], old_join_id, "复用已取消行保留原 joinId")
    check.eq(int(scalar(f"SELECT joined_count FROM activity WHERE id={aid}")), 5, "恢复报名只加一次名额")
    check.eq(int(scalar(f"SELECT COUNT(*) FROM activity_join WHERE activity_id={aid} AND user_id={USERS['m4_s4']}")), 1, "取消后重报不产生重复行")

    # Last-seat concurrency on a fresh quota=1 activity with independent authenticated sessions.
    race_act = ok(admin.post("/api/activity/publish", {**base, "title": "最后一个名额并发验证", "quota": 1,
                                                       "startAt": fmt_dt(now + timedelta(hours=1)), "endAt": fmt_dt(now + timedelta(days=3))},
                            new_key()), "创建名额=1的并发验证活动")
    race_id = race_act["activityId"]
    barrier = threading.Barrier(8)
    results = {}
    errors = []
    def racer(i):
        try:
            barrier.wait(timeout=10)
            results[i] = CLIENT[f"m4_s{i}"].post("/api/activity/join", {"activityId": race_id}, new_key())
        except Exception as exc:  # noqa: BLE001 - collected per thread
            errors.append(repr(exc))
    threads = [threading.Thread(target=racer, args=(i,)) for i in range(1, 9)]
    for t in threads: t.start()
    for t in threads: t.join(timeout=40)
    check.ok(not errors and len(results) == 8, "8 个并发报名请求全部返回 HTTP/JSON", {"errors": errors, "count": len(results)})
    codes = sorted(r["code"] for r in results.values())
    check.ok(codes.count(0) == 1 and codes.count(2014) == 7, "最后名额8人并发仅1人成功、7人返回2014", codes)
    check.eq(int(scalar(f"SELECT joined_count FROM activity WHERE id={race_id}")), 1, "并发后 joined_count 权威值为1")
    check.eq(int(scalar(f"SELECT COUNT(*) FROM activity_join WHERE activity_id={race_id} AND status=1 AND is_deleted=0")), 1, "并发后有效报名行恰1条")
    winner_idx = next(i for i, r in results.items() if r["code"] == 0)
    winner_join = results[winner_idx]["data"]
    check.eq(winner_join["remaining"], 0, "并发成功者 remaining=0")
    # Simulate a cancelled row for winner and verify single re-activation.
    sql(f"UPDATE activity_join SET status=0 WHERE activity_id={race_id} AND user_id={USERS['m4_s' + str(winner_idx)]}")
    sql(f"UPDATE activity SET joined_count=0 WHERE id={race_id}")
    back = ok(CLIENT[f"m4_s{winner_idx}"].post("/api/activity/join", {"activityId": race_id}, new_key()), "已取消状态行重新报名成功")
    check.ok(back["joinId"] == winner_join["joinId"] and back["remaining"] == 0, "恢复使用原 joinId 且只占一个名额")
    check.eq(int(scalar(f"SELECT joined_count FROM activity WHERE id={race_id}")), 1, "取消后恢复报名 joined_count=1")
    check.eq(int(scalar(f"SELECT COUNT(*) FROM activity_join WHERE activity_id={race_id}")), 1, "取消后恢复报名无重复行")
    code(CLIENT["m4_s9"].post("/api/activity/join", {"activityId": race_id}, new_key()), 2014, "恢复后名额仍满，其他人2014")

    # Outcome summary: participantCount vs actual completed trades separately.
    outcome_title = "成交与参与分别统计验收"
    outcome_act = ok(admin.post("/api/activity/publish", {**base, "title": outcome_title, "quota": 8,
                                                        "startAt": fmt_dt(now + timedelta(hours=2)), "endAt": fmt_dt(now + timedelta(days=4))},
                             new_key()), "发布成果统计验收活动")
    out_id = outcome_act["activityId"]
    owners = [f"m4_s{i}" for i in range(4, 10)]
    items = {}
    for owner, tag in zip(owners, ["order", "donation", "live", None, "swap", "offer"]):
        items[owner] = None if tag is None else new_item(owner, spec=f"M4-OUT-{tag}", title=f"成果样品-{tag}")
    sql(f"UPDATE item SET trade_mode='exchange',price=NULL,expect_item='其他闲置物品' WHERE id={items['m4_s9']}")
    for owner in owners:
        ok(CLIENT[owner].post("/api/activity/join", {"activityId": out_id, "itemId": items[owner]}, new_key()), f"{owner} 报名成果统计活动")
    check.eq(int(scalar(f"SELECT joined_count FROM activity WHERE id={out_id}")), 6, "成果活动6个有效报名")
    # s4: real completed consignment order as target item.
    order_item = items["m4_s4"]
    sql(f"UPDATE item SET status=3,lock_type=NULL,lock_ref_id=NULL WHERE id={order_item}")
    sql(f"""INSERT INTO exchange_order(order_no,item_id,from_user_id,to_user_id,trade_mode,agreed_price,order_status,finished_at,created_at,updated_at,is_deleted)
        VALUES ('QAOUT-{uuid.uuid4().hex[:20]}',{order_item},{USERS['m4_s4']},{USERS['m4_s10']},'consign',88.00,3,NOW(),NOW(),NOW(),0)""")
    # s5: completed donation only (item COMPLETE but no trade) must not be a 成交.
    donation_item = items["m4_s5"]
    sql(f"UPDATE item SET status=3,lock_type=NULL,lock_ref_id=NULL WHERE id={donation_item}")
    sql(f"""INSERT INTO donation(item_id,donor_id,club_id,purpose,status,active_item_id,certificate_status,received_at)
        VALUES ({donation_item},{USERS['m4_s5']},{CLUBS['green']},'QA成果仅捐赠',2,{donation_item},0,NOW())""")
    # s6 live stays live.
    # s7 has no item at all.
    # s8: completed three-party swap membership referencing the item.
    swap_item = items["m4_s8"]
    sql(f"UPDATE item SET status=3,lock_type=NULL,lock_ref_id=NULL WHERE id={swap_item}")
    swap_dummy = new_item("m4_s10", spec="M4-OUT-DUMMY", title="换物组内另一人物品")
    gid = insert(f"""INSERT INTO swap_group(group_no,campus,status,finished_at,created_at,updated_at,is_deleted)
        VALUES ('QASWAP-{uuid.uuid4().hex[:18]}','main',3,NOW(),NOW(),NOW(),0)""")
    sql(f"""INSERT INTO swap_member(group_id,user_id,give_item_id,receive_item_id,confirmed,appointment_ok,is_deleted)
        VALUES ({gid},{USERS['m4_s8']},{swap_item},{swap_dummy},1,1,0)""")
    # s9: real completed exchange order where linked item is the offer side.
    offer_item = items["m4_s9"]
    sql(f"UPDATE item SET status=3,lock_type=NULL,lock_ref_id=NULL WHERE id={offer_item}")
    target_dummy = new_item("m4_s10", spec="M4-OUT-TARGET", title="交换另一侧物品")
    sql(f"""INSERT INTO exchange_order(order_no,item_id,offer_item_id,from_user_id,to_user_id,trade_mode,order_status,finished_at,created_at,updated_at,is_deleted)
        VALUES ('QAOFFER-{uuid.uuid4().hex[:18]}',{target_dummy},{offer_item},{USERS['m4_s9']},{USERS['m4_s10']},'exchange',3,NOW(),NOW(),NOW(),0)""")
    # Deleted / cancelled trades must not inflate counts: add cancelled order for live item.
    sql(f"""INSERT INTO exchange_order(order_no,item_id,from_user_id,to_user_id,trade_mode,order_status,created_at,updated_at,is_deleted)
        VALUES ('QACANCEL-{uuid.uuid4().hex[:18]}',{items['m4_s6']},{USERS['m4_s6']},{USERS['m4_s10']},'consign',4,NOW(),NOW(),0)""")
    ended = ok(admin.post("/api/activity/end", {"activityId": out_id, "reason": "QA 活动结束"}, new_key()), "管理员结束活动成功")
    check.ok(ended["status"] == 3 and ended["participantCount"] == 6 and ended["joinedCount"] == 6,
             "结束后参与人数=有效报名人数=6（含未携物/未成交者）")
    check.ok(ended["completeCount"] == 3, "真实成交仅计3件：普通订单目标物、交换订单 offer 物、三人组完成物；捐赠/在售/取消不计", ended)
    check.eq(int(scalar(f"SELECT status FROM activity WHERE id={out_id}")), 3, "结束后 activity.status=3 落库")
    listed = ok(CLIENT["guest"].get(f"/api/activity/list?status=3&page=1&pageSize=100"), "按已结束状态筛选公开活动")
    listed_row = next((x for x in listed["list"] if x["activityId"] == out_id), None)
    check.ok(listed_row is not None and listed_row["participantCount"] == 6 and listed_row["completeCount"] == 3,
             "列表同样分别返回参与人数6与真实成交数3", listed_row)
    code(admin.post("/api/activity/end", {"activityId": out_id}, new_key()), 2005, "已结束活动再次结束2005")
    code(admin.post("/api/activity/update", {"activityId": out_id, "title": "结束后不能改"}, new_key()), 2005, "已结束活动不可编辑2005")
    check.eq(int(scalar(f"SELECT COUNT(*) FROM oper_log WHERE operation='activity.end' AND result_code=0 AND biz_id={out_id}")), 1, "活动结束写关键审计")
    # End club activity; it is currently enrolling with 5 joined, no completed trade rows for its linked items.
    end_other = ok(c1.post("/api/activity/end", {"activityId": aid, "reason": "社团自行结束"}, new_key()), "所属社团结束自己的活动")
    check.ok(end_other["status"] == 3 and end_other["participantCount"] >= 4 and end_other["completeCount"] == 0,
             "社团活动结束：参与人数按实际报名统计，成交为0不把报名当成交")
    code(c1.post("/api/activity/end", {"activityId": aid}, new_key()), 2005, "社团重复结束已结束活动2005")

    # Scheduled expiry: push end time to the past and wait for the one-second QA cron.
    exp = ok(admin.post("/api/activity/publish", {**base, "title": "到期自动结束验证", "quota": 12}, new_key()), "创建到期自动结束验证活动")
    exp_id = exp["activityId"]
    past_end = now - timedelta(minutes=2)
    past_start = now - timedelta(hours=2)
    sql(f"UPDATE activity SET start_at='{fmt_dt(past_start)}',end_at='{fmt_dt(past_end)}' WHERE id={exp_id}")
    wait_until(lambda: scalar(f"SELECT status FROM activity WHERE id={exp_id}") == "3", "到期活动由定时任务自动结束", timeout=10)
    check.eq(int(scalar(f"SELECT status FROM activity WHERE id={exp_id}")), 3, "到期活动自动置为已结束3")
    code(s10 := CLIENT["m4_s10"].post("/api/activity/join", {"activityId": exp_id}, new_key()), 2005, "已过期活动不能报名2005")
    check.eq(int(scalar(f"SELECT joined_count FROM activity WHERE id={exp_id}")), 0, "过期报名不占名额")
    return {**state, "activity": aid, "activityOutcome": out_id}


def insert_order(item_id, prices=None, mode="consign", status=3, finished=None, created=None, excluded=0,
                 deleted=0, reason=None, from_user="m4_s10", to_user="m4_s11", offer_item=None,
                 appointment=None, appointment_ok=0, target_owner="m4_s10"):
    price_sql = "NULL" if prices is None else str(prices)
    finished_sql = f"'{fmt_dt(finished)}'" if finished else "NULL"
    created_sql = f"'{fmt_dt(created or finished or datetime.now())}'"
    reason_sql = f"'{reason}'" if reason else "NULL"
    offer_sql = str(offer_item) if offer_item is not None else "NULL"
    appt_sql = f"'{fmt_dt(appointment)}'" if appointment else "NULL"
    return insert(f"""INSERT INTO exchange_order(order_no,item_id,offer_item_id,from_user_id,to_user_id,trade_mode,agreed_price,
        order_status,appointment_at,appointment_from_ok,appointment_to_ok,finished_at,price_excluded,price_exclude_reason,
        created_at,updated_at,is_deleted) VALUES ('M4QA{uuid.uuid4().hex[:24]}',{item_id},{offer_sql},{USERS[from_user]},
        {USERS[to_user]},'{mode}',{price_sql},{status},{appt_sql},{appointment_ok},{appointment_ok},{finished_sql},
        {excluded},{reason_sql},{created_sql},{created_sql},{deleted})""")


def add_market_samples(spec, prices, day_offsets, base, tag="sample"):
    made = []
    for idx, (price, offset) in enumerate(zip(prices, day_offsets)):
        item = new_item("m4_s10", category=11, course="CS101", spec=spec, title=f"{tag}-{idx + 1}",
                        mode="consign", price=999, status=3)
        finished = base - timedelta(days=offset)
        oid = insert_order(item, price, "consign", 3, finished, finished)
        made.append((oid, item, price, finished))
    return made


def insert_stat(day, campus, dimension, key, publish=0, complete=0, donation=0, breach=0, demand=0, responded=0,
                seconds=0, appointment=0, appointment_done=0):
    sql(f"""INSERT INTO stat_daily(stat_date,campus,dimension,dimension_key,publish_count,complete_count,donation_count,
        breach_count,demand_count,responded_count,response_seconds_sum,appointment_count,appointment_complete_count,is_deleted)
        VALUES ('{day}',{chr(39)}{campus}{chr(39)},{chr(39)}{dimension}{chr(39)},{chr(39)}{key}{chr(39)},{publish},{complete},{donation},{breach},
        {demand},{responded},{seconds},{appointment},{appointment_done},0)
        ON DUPLICATE KEY UPDATE publish_count=VALUES(publish_count),complete_count=VALUES(complete_count),
        donation_count=VALUES(donation_count),breach_count=VALUES(breach_count),demand_count=VALUES(demand_count),
        responded_count=VALUES(responded_count),response_seconds_sum=VALUES(response_seconds_sum),
        appointment_count=VALUES(appointment_count),appointment_complete_count=VALUES(appointment_complete_count),is_deleted=0""")


def test_stats_and_market(state):
    print("\n[4.4] 统计总览/趋势/漏斗/导出、180天市场价、5笔门槛、异常排除与重算、同日重算")
    from decimal import Decimal
    from io import BytesIO
    from openpyxl import load_workbook

    admin, s1, c1 = CLIENT["m4_admin"], CLIENT["m4_s1"], CLIENT["m4_club1"]
    guest = CLIENT["guest"]
    now = datetime.now().replace(microsecond=0)
    base = now.replace(hour=12, minute=0, second=0)
    # ---------------- E08 / API-116 market price ----------------
    main_spec = "M4-MARKET-MAIN"
    main_prices = [100, 120, 140, 160, 180, 200]
    main_offsets = [100, 90, 80, 70, 60, 50]
    main = add_market_samples(main_spec, main_prices, main_offsets, base, "market-main")
    outlier = main[-1][0]
    four_spec = "M4-MARKET-FOUR"
    add_market_samples(four_spec, [50, 60, 70, 80], [45, 35, 25, 15], base, "market-four")
    five_spec = "M4-MARKET-FIVE"
    add_market_samples(five_spec, [50, 60, 70, 80, 90], [40, 30, 20, 10, 5], base, "market-five")
    # Invalid samples for main_spec: only real completed, positive, unexcluded recent consign deals of a consigned item.
    inv_item = new_item("m4_s10", spec=main_spec, title="市场异常样本-寄售物品", mode="consign", price=999, status=3)
    inv_exchange_item = new_item("m4_s10", spec=main_spec, title="市场异常样本-交换物品", mode="exchange", price=None,
                                 expect="其他物品", status=3)
    invalid_orders = []
    invalid_orders.append(insert_order(inv_item, 999, "consign", 2, base - timedelta(days=2)))           # not completed
    invalid_orders.append(insert_order(inv_item, 777, "consign", 3, base - timedelta(days=3), excluded=1, reason="已排除"))
    invalid_orders.append(insert_order(inv_item, 888, "consign", 3, now - timedelta(days=181)))          # beyond 180d
    invalid_orders.append(insert_order(inv_item, 555, "exchange", 3, base - timedelta(days=4)))          # exchange
    invalid_orders.append(insert_order(inv_item, 500, "consign", 3, base - timedelta(days=5), deleted=1)) # deleted
    invalid_orders.append(insert_order(inv_exchange_item, 444, "consign", 3, base - timedelta(days=6)))   # item not consign
    invalid_orders.append(insert_order(inv_item, None, "consign", 3, base - timedelta(days=7)))           # null amount
    other_item = new_item("m4_s10", spec="M4-MARKET-OTHER", title="市场不同规格", status=3)
    invalid_orders.append(insert_order(other_item, 666, "consign", 3, base - timedelta(days=8)))          # other spec

    price = ok(guest.get("/api/market/price?specKey=" + main_spec), "公开市场价查询（未登录、Redis 不可用仍查库）")
    check.ok(price["insufficient"] is False and price["sampleSize"] == 6 and price["mean"] == "150.00"
             and price["min"] == "100.00" and price["max"] == "200.00",
             "6笔有效寄售样本：均价150.00/区间100.00—200.00/样本量6；异常/非寄售/超期不计", price)
    check.eq(price["startAt"], fmt_dt(base - timedelta(days=100)), "达标视图返回最早成交时间 startAt")
    check.eq(price["endAt"], fmt_dt(base - timedelta(days=50)), "达标视图返回最晚成交时间 endAt")
    check.ok(isinstance(price["mean"], str) and isinstance(price["min"], str) and isinstance(price["max"], str),
             "市场价 decimal 字符串输出")
    p5 = ok(guest.get("/api/market/price?specKey=" + five_spec), "恰好5笔样本达到展示门槛")
    check.ok(p5["insufficient"] is False and p5["sampleSize"] == 5 and p5["mean"] == "70.00"
             and p5["min"] == "50.00" and p5["max"] == "90.00", "5笔显示均价/区间/样本量/时间", p5)
    p4 = ok(guest.get("/api/market/price?specKey=" + four_spec), "4笔样本只返回样本不足")
    check.ok(p4["insufficient"] is True and p4["sampleSize"] == 4 and p4["mean"] is None and p4["min"] is None
             and p4["max"] is None and p4["startAt"] is None and p4["endAt"] is None,
             "4笔：insufficient=true、均值/区间/时间全为 null，仅返回真实样本量4", p4)
    p0 = ok(guest.get("/api/market/price?specKey=M4-NOT-EXIST"), "无成交规格不造值")
    check.ok(p0["insufficient"] is True and p0["sampleSize"] == 0 and p0["mean"] is None, "无样本返回 sampleSize=0 且价格 null")
    filtered = ok(guest.get(f"/api/market/price?specKey={main_spec}&courseId={COURSES['CS101']}&categoryId=11"), "带 courseId/categoryId 的精确过滤")
    check.ok(filtered["sampleSize"] == 6 and filtered["mean"] == "150.00", "同课程同分类过滤结果一致")
    p_other_course = ok(guest.get(f"/api/market/price?specKey={main_spec}&courseId={COURSES['CS201']}"), "不同课程过滤")
    check.ok(p_other_course["sampleSize"] == 0 and p_other_course["insufficient"] is True, "不同课程不计入样本")
    p_other_category = ok(guest.get(f"/api/market/price?specKey={main_spec}&categoryId=2"), "不同分类过滤")
    check.ok(p_other_category["sampleSize"] == 0 and p_other_category["insufficient"] is True, "不同分类不计入样本")
    code(guest.get("/api/market/price"), 1001, "market price 缺 specKey 返回1001")
    code(guest.get("/api/market/price?specKey=%20%20"), 1001, "specKey 空白返回1001")
    code(guest.get("/api/market/price?specKey=" + "x" * 121), 1001, "specKey 超过120返回1001")
    code(guest.get(f"/api/market/price?specKey={main_spec}&courseId=0"), 1001, "courseId 非正返回1001")
    code(guest.get(f"/api/market/price?specKey={main_spec}&categoryId=-1"), 1001, "categoryId 非正返回1001")

    # API-120：异常成交核查标记、权限、同事务关键审计、排除后重算与缓存失效。
    code(s1.post("/api/admin/market/exclude", {"orderId": outlier, "reason": "学生不能核查"}, new_key()), 1003, "学生不能排除异常成交1003")
    code(c1.post("/api/admin/market/exclude", {"orderId": outlier, "reason": "社团不能核查"}, new_key()), 1003, "社团不能排除异常成交1003")
    code(guest.post("/api/admin/market/exclude", {"orderId": outlier, "reason": "匿名不能核查"}, new_key()), 1002, "未登录不能排除异常成交1002")
    code(admin.post("/api/admin/market/exclude", {"orderId": outlier, "reason": "  "}, new_key()), 1001, "排除理由空白1001")
    code(admin.post("/api/admin/market/exclude", {"orderId": outlier}, new_key()), 1001, "排除缺少理由1001")
    pending_invalid = invalid_orders[0]
    code(admin.post("/api/admin/market/exclude", {"orderId": pending_invalid, "reason": "非已完成单"}, new_key()), 2005, "未完成订单不可排除2005")
    exchange_order_id = invalid_orders[3]
    code(admin.post("/api/admin/market/exclude", {"orderId": exchange_order_id, "reason": "非寄售单"}, new_key()), 2005, "非寄售订单不可排除2005")
    code(admin.post("/api/admin/market/exclude", {"orderId": 999999, "reason": "不存在"}, new_key()), 2005, "不存在订单排除返回2005")
    check.ok(int(scalar(f"SELECT price_excluded FROM exchange_order WHERE id={exchange_order_id}")) == 0, "无效排除请求不改价格标记")
    exclude_reason = "QA核查：异常高价，人工复核排除"
    recomputed = ok(admin.post("/api/admin/market/exclude", {"orderId": outlier, "reason": exclude_reason}, new_key()),
                    "管理员排除异常成交并立即返回重算结果")
    check.ok(recomputed["insufficient"] is False and recomputed["sampleSize"] == 5 and recomputed["mean"] == "140.00"
             and recomputed["min"] == "100.00" and recomputed["max"] == "180.00",
             "排除200.00异常样本后重算：5笔、均价140.00、区间100.00—180.00", recomputed)
    check.eq(recomputed["startAt"], fmt_dt(base - timedelta(days=100)), "重算结果 startAt 不变（最早样本仍在）")
    check.eq(recomputed["endAt"], fmt_dt(base - timedelta(days=60)), "重算结果 endAt 回退到剩余最晚样本")
    excl = rows(f"SELECT price_excluded,price_exclude_reason FROM exchange_order WHERE id={outlier}")[0]
    check.ok(excl[0] == "1" and excl[1] == exclude_reason, "数据库 price_excluded=1 且保留核查理由")
    audit = rows(f"SELECT operator_id,result_code,summary FROM oper_log WHERE operation='market.exclude' AND biz_type='exchange_order' AND biz_id={outlier} ORDER BY id DESC LIMIT 1")[0]
    check.ok(int(audit[0]) == USERS["m4_admin"] and audit[1] == "0" and "after=1" in audit[2],
             "异常排除写关键审计（管理员、结果码0、状态变化0→1）")
    after_public = ok(guest.get("/api/market/price?specKey=" + main_spec), "排除后公开查询立即使用最新样本")
    check.ok(after_public["sampleSize"] == 5 and after_public["mean"] == "140.00" and after_public["max"] == "180.00",
             "公开查询不再包含被排除异常成交", after_public)
    after_filtered = ok(guest.get(f"/api/market/price?specKey={main_spec}&courseId={COURSES['CS101']}&categoryId=11"), "排除后带过滤重新查询")
    check.ok(after_filtered["sampleSize"] == 5 and after_filtered["mean"] == "140.00", "带过滤视图同样重算一致")
    repeat_excl = ok(admin.post("/api/admin/market/exclude", {"orderId": outlier, "reason": "第二次不同理由"}, new_key()),
                     "已排除订单再次提交排除为幂等成功")
    check.eq(repeat_excl["mean"], "140.00", "重复排除重算结果一致")
    check.eq(rows(f"SELECT price_excluded,price_exclude_reason FROM exchange_order WHERE id={outlier}")[0][1], exclude_reason,
             "重复排除不覆盖首次留存的核查理由")
    # Excluding one of exactly five samples drops below threshold and hides values.
    five_ids = [r[0] for r in rows(f"SELECT o.id FROM exchange_order o JOIN item i ON i.id=o.item_id WHERE i.spec_key='{five_spec}' ORDER BY o.id")]
    dropped = ok(admin.post("/api/admin/market/exclude", {"orderId": five_ids[0], "reason": "阈值回退验证"}, new_key()),
                 "排除恰好5笔中的一笔")
    check.ok(dropped["insufficient"] is True and dropped["sampleSize"] == 4 and dropped["mean"] is None and dropped["max"] is None,
             "排除后不足5笔立即回退样本不足，不展示旧均价/区间", dropped)

    # ---------------- F11 controlled stat_daily rows ----------------
    ctl = (now - timedelta(days=40)).date().isoformat()
    insert_stat(ctl, "ALL", "total", "ALL", 10, 6, 2, 1, 8, 4, 400, 4, 3)
    insert_stat(ctl, "main", "total", "ALL", 6, 4, 1, 1, 5, 3, 180, 3, 2)
    insert_stat(ctl, "south", "total", "ALL", 4, 2, 1, 0, 3, 1, 220, 1, 1)
    for campus in ("ALL", "main", "south"):
        insert_stat(ctl, campus, "category", "11", 7 if campus == "ALL" else (4 if campus == "main" else 3))
        insert_stat(ctl, campus, "category", "2", 3 if campus == "ALL" else (2 if campus == "main" else 1))
        insert_stat(ctl, campus, "mode", "exchange", 4 if campus == "ALL" else (2 if campus == "main" else 2))
        insert_stat(ctl, campus, "mode", "consign", 6 if campus == "ALL" else (4 if campus == "main" else 2))

    ov = ok(admin.get(f"/api/admin/stats/overview?from={ctl}&to={ctl}&campus=ALL"), "管理员总览（ALL，固定已知数据）")
    check.ok(ov["publishCount"] == 10 and ov["completeCount"] == 6 and ov["donationCount"] == 2 and ov["breachCount"] == 1
             and ov["demandCount"] == 8 and ov["respondedCount"] == 4, "总览汇总9项计数（区间合计）", ov)
    check.eq(ov["responseRate"], "0.5000", "求物响应率=responded/demand=4/8=0.5000")
    check.eq(ov["firstResponseSeconds"], 100, "首次响应平均秒数=response_seconds_sum/responded=400/4=100")
    check.eq(ov["appointmentCompleteRate"], "0.7500", "预约完成率=appointment_complete/appointment=3/4=0.7500")
    check.eq(ov["verifyRate"], "0.8571", "核销率=complete/(complete+breach)=6/7=0.8571")
    check.ok(all(isinstance(ov[k], str) for k in ("responseRate", "appointmentCompleteRate", "verifyRate")),
             "比率以 decimal 字符串返回，firstResponseSeconds 为整数")
    ov_main = ok(admin.get(f"/api/admin/stats/overview?from={ctl}&to={ctl}&campus=main"), "总览按校区筛选 main")
    check.ok(ov_main["publishCount"] == 6 and ov_main["completeCount"] == 4 and ov_main["donationCount"] == 1
             and ov_main["breachCount"] == 1 and ov_main["demandCount"] == 5 and ov_main["respondedCount"] == 3
             and ov_main["responseRate"] == "0.6000" and ov_main["firstResponseSeconds"] == 60
             and ov_main["appointmentCompleteRate"] == "0.6667" and ov_main["verifyRate"] == "0.8000",
             "校区筛选只汇总该校区行，不重复加ALL；比率按该校区重算", ov_main)
    ov_south = ok(admin.get(f"/api/admin/stats/overview?from={ctl}&to={ctl}&campus=south"), "总览按校区筛选 south")
    check.ok(ov_south["publishCount"] == 4 and ov_south["completeCount"] == 2 and ov_south["responseRate"] == "0.3333"
             and ov_south["firstResponseSeconds"] == 220 and ov_south["verifyRate"] == "1.0000", "南校区总览口径正确", ov_south)
    # Entirely empty window -> zeros and null ratios, never invented numbers.
    empty_ov = ok(admin.get("/api/admin/stats/overview?from=2020-01-01&to=2020-01-02&campus=ALL"), "无数据区间总览")
    check.ok(all(empty_ov[k] == 0 for k in ("publishCount", "completeCount", "donationCount", "breachCount", "demandCount", "respondedCount"))
             and all(empty_ov[k] is None for k in ("responseRate", "firstResponseSeconds", "appointmentCompleteRate", "verifyRate")),
             "无数据：计数0、所有比率/响应时长 null，不造值", empty_ov)
    default_ov = ok(admin.get("/api/admin/stats/overview"), "总览日期缺省默认近30天")
    check.ok(default_ov["publishCount"] == 0 and default_ov["responseRate"] is None, "默认近30天不含40天前受控数据，空时仍为0/null")
    code(s1.get(f"/api/admin/stats/overview?from={ctl}&to={ctl}"), 1003, "非管理员不能看总览1003")
    code(guest.get(f"/api/admin/stats/overview?from={ctl}&to={ctl}"), 1002, "未登录不能看总览1002")
    code(admin.get(f"/api/admin/stats/overview?from={ctl}&to=2020-01-01"), 1001, "总览 from>to 返回1001")
    code(admin.get(f"/api/admin/stats/overview?from={ctl}"), 1001, "总览只传一端日期返回1001")
    code(admin.get(f"/api/admin/stats/overview?from={ctl}&to={ctl}&campus=bad"), 1001, "总览非法校区返回1001")

    trend = ok(admin.get(f"/api/admin/stats/trend?from={ctl}&to={ctl}&campus=ALL"), "趋势与分类/模式分布")
    def points(dim, key=None):
        return [p for p in trend if p["dimension"] == dim and (key is None or p["dimensionKey"] == key)]
    total_values = {p["dimensionKey"]: Decimal(str(p["value"])) for p in points("total")}
    check.ok(total_values == {"publish": Decimal(10), "complete": Decimal(6), "donation": Decimal(2), "breach": Decimal(1), "demand": Decimal(8)},
             "趋势 total 返回每日发布/完成/入库/违约/求物计数点", total_values)
    category_values = {p["dimensionKey"]: Decimal(str(p["value"])) for p in points("category")}
    mode_values = {p["dimensionKey"]: Decimal(str(p["value"])) for p in points("mode")}
    check.ok(category_values == {"11": Decimal(7), "2": Decimal(3)} and sum(category_values.values()) == Decimal(10),
             "分类分布按 categoryId 返回发布数，合计等于总发布10", category_values)
    check.ok(mode_values == {"exchange": Decimal(4), "consign": Decimal(6)} and sum(mode_values.values()) == Decimal(10),
             "模式分布 exchange=4、consign=6", mode_values)
    check.ok(all(p["date"] == ctl for p in trend), "StatsPoint.date 对应统计日期")
    trend_main = ok(admin.get(f"/api/admin/stats/trend?from={ctl}&to={ctl}&campus=main"), "趋势按校区筛选")
    mt = {p["dimensionKey"]: Decimal(str(p["value"])) for p in trend_main if p["dimension"] == "total"}
    check.ok(mt["publish"] == Decimal(6) and mt["demand"] == Decimal(5), "主校区趋势只返回该校区数据")
    code(admin.get("/api/admin/stats/trend?from=2020-01-02&to=2020-01-01"), 1001, "趋势日期倒置1001")
    code(admin.get(f"/api/admin/stats/trend?campus=main&to={ctl}"), 1001, "趋势缺 from 返回1001")
    code(s1.get(f"/api/admin/stats/trend?from={ctl}&to={ctl}"), 1003, "非管理员不能看趋势1003")
    empty_trend = ok(admin.get("/api/admin/stats/trend?from=2019-01-01&to=2019-01-02&campus=ALL"), "趋势无数据返回空数组")
    check.eq(empty_trend, [], "无数据趋势为[]，不是伪零点")
    code(admin.get(f"/api/admin/stats/trend?from={ctl}&to={ctl}&campus=bad"), 1001, "趋势非法校区1001")

    # ---------------- Funnel from same-cohort real exchange_order labels ----------------
    fday_dt = (now - timedelta(days=22)).replace(hour=10, minute=0, second=0, microsecond=0)
    fday = fday_dt.date().isoformat()
    f_items = {}
    for key, campus in [("done", "main"), ("hand", "main"), ("confirmed", "main"), ("pending", "main"), ("cancelled", "south")]:
        f_items[key] = new_item("m4_s2", spec="M4-FUNNEL", title=f"漏斗样本-{key}", campus=campus)
    f_appt = fday_dt + timedelta(hours=2)
    insert_order(f_items["done"], 50, "consign", 3, fday_dt + timedelta(hours=3), fday_dt, from_user="m4_s1", to_user="m4_s2",
                 appointment=f_appt, appointment_ok=1)
    insert_order(f_items["hand"], 50, "consign", 2, None, fday_dt, from_user="m4_s1", to_user="m4_s2",
                 appointment=f_appt, appointment_ok=1)
    insert_order(f_items["confirmed"], 50, "consign", 1, None, fday_dt, from_user="m4_s1", to_user="m4_s2")
    insert_order(f_items["pending"], 50, "consign", 0, None, fday_dt, from_user="m4_s1", to_user="m4_s2")
    insert_order(f_items["cancelled"], 50, "consign", 4, None, fday_dt, from_user="m4_s1", to_user="m4_s2")
    # 统计环境必须单独关闭 order-cron，避免历史队列在断言前被正常超时关闭。
    # 保持进行中订单与占用相符，避免误触释放不存在的物品锁。
    sql(f"""UPDATE item i JOIN exchange_order o ON o.item_id=i.id
        SET i.status=IF(o.order_status=3,3,2),
            i.lock_type=IF(o.order_status=3,NULL,'order'),
            i.lock_ref_id=IF(o.order_status=3,NULL,o.id)
        WHERE i.id IN ({','.join(str(f_items[k]) for k in ('done','hand','confirmed','pending'))})
          AND o.order_status IN (0,1,2,3)""")
    check.eq(int(scalar(f"""SELECT COUNT(*) FROM item i JOIN exchange_order o ON i.lock_ref_id=o.id
        WHERE i.id IN ({','.join(str(f_items[k]) for k in ('hand','confirmed','pending'))})
          AND i.status=2 AND i.lock_type='order' AND i.id=o.item_id AND i.owner_id=o.to_user_id""")),
        3, "统计用的三笔未完结订单均有对应物品锁")
    funnel = ok(admin.get(f"/api/admin/stats/funnel?from={fday}&to={fday}&campus=ALL"), "转化漏斗返回四阶段")
    check.ok([p["stage"] for p in funnel] == ["发起流转", "确认接单", "进入面交", "完成核销"], "漏斗阶段名称与顺序")
    check.eq([p["count"] for p in funnel], [5, 3, 2, 1], "同一cohort漏斗计数：发起5→确认3→面交2→完成1，单调且取消不误计")
    funnel_main = ok(admin.get(f"/api/admin/stats/funnel?from={fday}&to={fday}&campus=main"), "漏斗按主校区筛选")
    check.eq([p["count"] for p in funnel_main], [4, 3, 2, 1], "主校区漏斗剔除南校区订单：4→3→2→1")
    funnel_south = ok(admin.get(f"/api/admin/stats/funnel?from={fday}&to={fday}&campus=south"), "漏斗按南校区筛选")
    check.eq([p["count"] for p in funnel_south], [1, 0, 0, 0], "南校区仅1笔待确认未确认：1→0→0→0")
    code(admin.get(f"/api/admin/stats/funnel?from={fday}"), 1001, "漏斗缺 to 返回1001")
    code(admin.get("/api/admin/stats/funnel?from=2020-01-02&to=2020-01-01"), 1001, "漏斗日期倒置返回1001")
    code(s1.get(f"/api/admin/stats/funnel?from={fday}&to={fday}"), 1003, "非管理员不能看漏斗1003")
    code(admin.get(f"/api/admin/stats/funnel?from={fday}&to={fday}&campus=bad"), 1001, "漏斗非法校区1001")
    funnel_empty = ok(admin.get("/api/admin/stats/funnel?from=2019-01-01&to=2019-01-01&campus=ALL"), "漏斗无数据日期")
    check.eq([p["count"] for p in funnel_empty], [0, 0, 0, 0], "无数据漏斗计数全0，不造转化")

    # ---------------- Export consistency for controlled range ----------------
    got = admin.request("GET", f"/api/admin/stats/export?from={ctl}&to={ctl}&campus=ALL")
    xlsx_type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    check.ok(got["status"] == 200 and got["type"] == xlsx_type and got["raw"][:2] == b"PK", "统计报表导出返回 XLSX")
    wb = load_workbook(BytesIO(got["raw"]), read_only=True, data_only=True)
    check.eq(wb.sheetnames, ["日统计"], "统计导出工作表名")
    data = list(wb.active.iter_rows(values_only=True))
    wb.close()
    check.eq(list(data[0]), ["日期", "校区", "维度", "维度值", "有效发布", "已完成", "实际入库", "确认违约", "有效求物", "已响应",
                             "首次响应总秒数", "有效预约", "预约后完成"], "统计导出表头")
    exported = data[1:]
    db_rows = rows(f"""SELECT DATE_FORMAT(stat_date,'%Y-%m-%d'),campus,dimension,dimension_key,publish_count,complete_count,donation_count,
        breach_count,demand_count,responded_count,response_seconds_sum,appointment_count,appointment_complete_count
        FROM stat_daily WHERE stat_date='{ctl}' AND campus='ALL' AND is_deleted=0 ORDER BY id""")
    check.ok(len(exported) == len(db_rows) == 5, "受控日 ALL 导出5行（total + category×2 + mode×2）与数据库行数一致", {"xlsx": len(exported), "db": len(db_rows)})
    db_norm = []
    for r in db_rows:
        db_norm.append(tuple([str(r[0]), r[1], r[2], r[3]] + [Decimal(x) for x in r[4:]]))
    xl_norm = []
    for r in exported:
        vals = list(r)
        if isinstance(vals[0], (datetime,)):
            vals[0] = vals[0].date().isoformat()
        else:
            vals[0] = str(vals[0])[:10]
        xl_norm.append(tuple(vals[:4] + [Decimal(str(int(v) if isinstance(v, float) and v.is_integer() else v)) for v in vals[4:]]))
    check.ok(xl_norm == db_norm, "统计 Excel 每行每列与数据库明细一致", {"xlsx": xl_norm, "db": db_norm})
    got_main = admin.request("GET", f"/api/admin/stats/export?from={ctl}&to={ctl}&campus=main")
    wb = load_workbook(BytesIO(got_main["raw"]), read_only=True, data_only=True)
    exported_main = list(wb.active.iter_rows(values_only=True))[1:]
    wb.close()
    db_main = rows(f"SELECT campus,dimension,dimension_key FROM stat_daily WHERE stat_date='{ctl}' AND campus='main' AND is_deleted=0 ORDER BY id")
    check.ok(len(exported_main) == len(db_main) == 5 and all(r[1] == "main" for r in exported_main),
             "统计导出校区过滤：main 5行且只含该校区")
    code(s1.get(f"/api/admin/stats/export?from={ctl}&to={ctl}"), 1003, "非管理员不能导出统计报表1003")
    bad_export = admin.request("GET", f"/api/admin/stats/export?from={ctl}&to=2020-01-01&campus=ALL")
    check.ok(bad_export["type"] == "application/json" and bad_export["json"]["code"] == 1001, "统计导出日期非法按 JSON 1001 返回")

    # ---------------- Scheduled aggregation from real facts, twice same day ----------------
    agg_day = (now - timedelta(days=1)).date()
    agg = agg_day.isoformat()
    y_start = f"{agg} 00:00:00"
    y_end = f"{(agg_day + timedelta(days=1)).isoformat()} 00:00:00"
    sql(f"""UPDATE item SET created_at='{agg} 09:00:00' WHERE is_deleted=0;
        UPDATE donation SET received_at='{agg} 11:00:00', updated_at='{agg} 11:00:00' WHERE status=2;
        UPDATE exchange_order SET finished_at='{agg} 15:00:00' WHERE order_status=3 AND is_deleted=0;
        UPDATE exchange_order SET appointment_at='{agg} 14:00:00', appointment_from_ok=1, appointment_to_ok=1 WHERE id=(
            SELECT id FROM (SELECT id FROM exchange_order WHERE order_status=3 AND finished_at='{agg} 15:00:00' ORDER BY id LIMIT 1) q);""")
    # Demand facts: one unanswered, two with first response at +120s/+300s, one withdrawn unanswered.
    demand_base = f"INSERT INTO demand(user_id,demand_type,course_id,category_id,title,spec_key,campus,deadline,status,first_response_at,created_at,updated_at,is_deleted) VALUES "
    sql(demand_base +
        f"({USERS['m4_s1']},0,{COURSES['CS101']},11,'统计求物样本一','M4-DEM-1','main',DATE_ADD('{agg} 00:00:00',INTERVAL 10 DAY),1,NULL,'{agg} 08:00:00','{agg} 08:00:00',0),"
        f"({USERS['m4_s2']},0,{COURSES['CS101']},11,'统计求物样本二','M4-DEM-2','main',DATE_ADD('{agg} 00:00:00',INTERVAL 10 DAY),1,'{agg} 08:02:00','{agg} 08:00:00','{agg} 08:02:00',0),"
        f"({USERS['m4_s3']},1,NULL,2,'统计求物样本三','M4-DEM-3','south',DATE_ADD('{agg} 00:00:00',INTERVAL 10 DAY),2,'{agg} 08:05:00','{agg} 08:00:00','{agg} 08:05:00',0),"
        f"({USERS['m4_s4']},1,NULL,2,'统计求物样本四','M4-DEM-4','main',DATE_ADD('{agg} 00:00:00',INTERVAL 10 DAY),4,NULL,'{agg} 08:00:00','{agg} 08:00:00',0)")

    def fact_counts():
        out = {}
        items = rows(f"SELECT campus,category_id,trade_mode FROM item WHERE is_deleted=0 AND status IN (1,2,3,4) AND created_at>='{y_start}' AND created_at<'{y_end}'")
        orders = rows(f"SELECT i.campus,i.category_id,o.trade_mode,o.order_status FROM exchange_order o JOIN item i ON i.id=o.item_id WHERE o.is_deleted=0 AND o.finished_at>='{y_start}' AND o.finished_at<'{y_end}' AND o.order_status=3")
        donations = rows(f"SELECT i.campus,i.category_id FROM donation d JOIN item i ON i.id=d.item_id WHERE d.is_deleted=0 AND d.status=2 AND d.received_at>='{y_start}' AND d.received_at<'{y_end}'")
        demands = rows(f"SELECT campus,category_id,first_response_at IS NOT NULL,TIMESTAMPDIFF(SECOND,created_at,first_response_at) FROM demand WHERE is_deleted=0 AND status IN (1,2,3,4) AND created_at>='{y_start}' AND created_at<'{y_end}' AND first_response_at IS NOT NULL")
        all_demands = rows(f"SELECT COUNT(*) FROM demand WHERE is_deleted=0 AND status IN (1,2,3,4) AND created_at>='{y_start}' AND created_at<'{y_end}'")[0][0]
        appts = rows(f"SELECT i.campus,o.order_status FROM exchange_order o JOIN item i ON i.id=o.item_id WHERE o.is_deleted=0 AND o.order_status IN (2,3,4,5) AND o.appointment_from_ok=1 AND o.appointment_to_ok=1 AND o.appointment_at>='{y_start}' AND o.appointment_at<'{y_end}'")
        swaps_done = int(scalar(f"SELECT COUNT(*) FROM swap_group WHERE is_deleted=0 AND status=3 AND finished_at>='{y_start}' AND finished_at<'{y_end}'"))
        swaps_appt = rows(f"SELECT status FROM swap_group WHERE is_deleted=0 AND status IN (2,3,4) AND appointment_at>='{y_start}' AND appointment_at<'{y_end}'")
        def row(campus=None):
            chosen_items = [x for x in items if campus is None or x[0] == campus]
            chosen_orders = [x for x in orders if campus is None or x[0] == campus]
            chosen_don = [x for x in donations if campus is None or x[0] == campus]
            chosen_dem = [x for x in demands if campus is None or x[0] == campus]
            chosen_appt = [x for x in appts if campus is None or x[0] == campus]
            return (len(chosen_items), len(chosen_orders), len(chosen_don), 0,
                    int(all_demands) if campus is None else len([x for x in rows(f"SELECT campus FROM demand WHERE is_deleted=0 AND status IN (1,2,3,4) AND created_at>='{y_start}' AND created_at<'{y_end}'") if x[0] == campus]),
                    len(chosen_dem), sum(int(x[3]) for x in chosen_dem),
                    len(chosen_appt) + (len(swaps_appt) if campus is None else 0),
                    len([x for x in chosen_appt if x[1] == "3"]) + (sum(1 for x in swaps_appt if x[0] == "3") if campus is None else 0))
        allrow = row(None)
        out["ALL"] = allrow
        for campus in ("main", "south"):
            out[campus] = row(campus)
        return out

    expected_day = fact_counts()
    # Wait for scheduled aggregation to publish expected ALL publish count.
    wait_until(lambda: scalar(f"SELECT publish_count FROM stat_daily WHERE stat_date='{agg}' AND campus='ALL' AND dimension='total' AND dimension_key='ALL'") == str(expected_day["ALL"][0]),
               "统计定时任务按真实事实聚合昨日", timeout=15)
    time.sleep(2.2)  # let a second scheduled pass overwrite the same day
    def read_totals():
        found = {}
        for r in rows(f"""SELECT campus,publish_count,complete_count,donation_count,breach_count,demand_count,responded_count,
            response_seconds_sum,appointment_count,appointment_complete_count FROM stat_daily
            WHERE stat_date='{agg}' AND dimension='total' AND dimension_key='ALL' ORDER BY campus"""):
            found[r[0]] = tuple(int(x) for x in r[1:])
        return found
    actual1 = read_totals()
    for campus in ("ALL", "main", "south"):
        check.eq(actual1.get(campus), expected_day[campus], f"stat_daily {agg} {campus} 总览计数与实时事实独立汇总一致（发布/完成/入库/违约/求物/响应/秒/预约/完成）")
    snap1 = rows(f"SELECT id,campus,dimension,dimension_key,publish_count,complete_count,donation_count,breach_count,demand_count,responded_count,response_seconds_sum,appointment_count,appointment_complete_count FROM stat_daily WHERE stat_date='{agg}' ORDER BY id")
    check.ok(len(snap1) > 0, "stat_daily 昨日有数据")
    # Recompute same day again via scheduled loop; all counter snapshots must be identical.
    time.sleep(2.2)
    snap2 = rows(f"SELECT id,campus,dimension,dimension_key,publish_count,complete_count,donation_count,breach_count,demand_count,responded_count,response_seconds_sum,appointment_count,appointment_complete_count FROM stat_daily WHERE stat_date='{agg}' ORDER BY id")
    check.ok(snap1 == snap2, "同一天定时重算两次，全部统计行计数与行集合完全一致（幂等 upsert）")
    # Distribution rows sum to total publish for ALL.
    all_cat = rows(f"SELECT SUM(publish_count) FROM stat_daily WHERE stat_date='{agg}' AND campus='ALL' AND dimension='category'")[0][0]
    all_mode = rows(f"SELECT SUM(publish_count) FROM stat_daily WHERE stat_date='{agg}' AND campus='ALL' AND dimension='mode'")[0][0]
    check.ok(int(all_cat) == int(all_mode) == expected_day["ALL"][0], "聚合表分类/模式发布合计均等于总发布数")
    ov_live = ok(admin.get(f"/api/admin/stats/overview?from={agg}&to={agg}&campus=ALL"), "总览从刚重算的 stat_daily 读取")
    check.ok(ov_live["publishCount"] == expected_day["ALL"][0] and ov_live["completeCount"] == expected_day["ALL"][1]
             and ov_live["donationCount"] == expected_day["ALL"][2] and ov_live["demandCount"] == expected_day["ALL"][4]
             and ov_live["respondedCount"] == expected_day["ALL"][5],
             "重算后总览与实时事实汇总一致", {"api": ov_live, "expected": expected_day["ALL"]})
    check.ok(ov_live["firstResponseSeconds"] == int(Decimal(expected_day["ALL"][6]) / Decimal(expected_day["ALL"][5])) if expected_day["ALL"][5] else ov_live["firstResponseSeconds"] is None,
             "首次响应平均时长与聚合分子分母一致", ov_live)
    return {**state, "statsDay": agg, "marketSpec": main_spec}


def test_departure(state):
    print("\n[4.3] 离校清单：兼容旧请求、逐件混授不同社团、编辑/幂等、7/3/1提醒、到期复查、拒收通知、关闭停转")
    s1 = CLIENT["m4_s1"]
    s2 = CLIENT["m4_s2"]
    now = datetime.now().replace(microsecond=0)
    deadline = now + timedelta(days=10)
    d1 = new_item("m4_s1", category=11, spec="M4-DEP-1", title="离校混授权限-教材")
    d2 = new_item("m4_s1", category=4, spec="M4-DEP-2", title="离校混授权限-文体用品")
    d3 = new_item("m4_s1", category=11, spec="M4-DEP-3", title="离校混授权限-不授权")
    body = {"name": "混合授权十日后到期清单", "deadline": fmt_dt(deadline),
            "items": [{"itemId": d1, "authorized": True, "clubId": CLUBS["green"]},
                      {"itemId": d2, "authorized": True, "clubId": CLUBS["help"]},
                      {"itemId": d3, "authorized": False}]}
    save_key = new_key("dep-save")
    saved = ok(s1.post("/api/departure/save", body, save_key), "API-101 创建含两种接收社团与一件不授权的清单")
    list1 = saved["listId"]
    check.ok(saved["status"] == 0 and saved["itemCount"] == 3 and saved["authorizedCount"] == 2 and saved["name"] == body["name"],
             "离校摘要返回清单状态/物品数3/授权数2")
    details = {int(r[1]): r for r in rows(f"SELECT id,item_id,authorized,IFNULL(club_id,0),IFNULL(active_item_id,0),status FROM departure_item WHERE list_id={list1} AND is_deleted=0")}
    check.ok(set(details) == {d1, d2, d3}, "三件明细各自落库")
    check.ok(details[d1][2] == "1" and int(details[d1][3]) == CLUBS["green"] and int(details[d1][4]) == d1 and details[d1][5] == "0",
             "明细1 授权给绿色循环社、active_item_id 占用")
    check.ok(details[d2][2] == "1" and int(details[d2][3]) == CLUBS["help"] and int(details[d2][4]) == d2 and details[d2][5] == "0",
             "同单明细2 授权给爱心助学社，与明细1社团不同")
    check.ok(details[d3][2] == "0" and int(details[d3][3]) == 0 and int(details[d3][4]) == d3 and details[d3][5] == "0",
             "同单明细3 未授权且无社团")
    dv = ok(s1.get(f"/api/departure/detail?listId={list1}"), "API-103 清单详情含逐件明细")
    check.ok(dv["listId"] == list1 and dv["status"] == 0 and dv["itemCount"] == 3 and dv["authorizedCount"] == 2 and len(dv["items"]) == 3,
             "详情摘要计数正确")
    by_item = {x["item"]["itemId"]: x for x in dv["items"]}
    check.ok(by_item[d1]["authorized"] is True and by_item[d1]["clubId"] == CLUBS["green"] and by_item[d1]["clubName"] == "绿色循环社",
             "详情回读明细1授权与社团名称")
    check.ok(by_item[d2]["authorized"] is True and by_item[d2]["clubId"] == CLUBS["help"] and by_item[d2]["clubName"] == "爱心助学社",
             "详情回读明细2不同社团及名称")
    check.ok(by_item[d3]["authorized"] is False and by_item[d3]["clubId"] is None and by_item[d3]["clubName"] is None,
             "详情回读未授权明细 clubId/clubName为空")
    # Idempotency & ownership.
    replay = ok(s1.post("/api/departure/save", body, save_key), "API-101 保存同键同参重放")
    check.eq(replay["listId"], list1, "保存重放返回同一清单")
    check.eq(int(scalar(f"SELECT COUNT(*) FROM departure_list WHERE user_id={USERS['m4_s1']} AND name='{body['name']}'")), 1, "保存重放不重复建清单")
    check.eq(int(scalar(f"SELECT COUNT(*) FROM departure_item WHERE list_id={list1}")), 3, "保存重放不重复建明细")
    code(s1.post("/api/departure/save", {**body, "name": "同键异参改名"}, save_key), 2028, "保存同键异参返回2028")
    code(s1.post("/api/departure/save", body, None), 1001, "保存缺少幂等键1001")
    code(s2.get(f"/api/departure/detail?listId={list1}"), 1003, "他��不能查看清单详情1003")
    code(s2.post("/api/departure/close", {"listId": list1}, new_key()), 1003, "他人不能关闭清单1003")
    other_mine = ok(s2.get("/api/departure/my?page=1&pageSize=100"), "学生2我的清单")
    check.ok(all(x["listId"] != list1 for x in other_mine["list"]), "我的清单仅本人数据")
    s2_item = new_item("m4_s2", category=11, spec="M4-DEP-LEGACY", title="学生2旧格式清单物品")
    code(s2.post("/api/departure/save", {"name": "占用他人物品", "deadline": fmt_dt(now + timedelta(days=12)),
                                         "clubId": CLUBS["green"], "itemIds": [s2_item], "authorized": True}, new_key()), 2005,
         "提交他人物品到清单返回2005") if False else None
    # s1 cannot claim s2's item.
    code(s1.post("/api/departure/save", {"name": "占用他人重物", "deadline": fmt_dt(now + timedelta(days=12)),
                                         "clubId": CLUBS["green"], "itemIds": [s2_item], "authorized": True}, new_key()), 2005,
         "不能用他人物品建清单2005")
    # Legacy single-value request remains compatible for old page payloads.
    legacy = ok(s2.post("/api/departure/save", {"name": "旧版单值授权兼容清单", "deadline": fmt_dt(now + timedelta(days=12)),
                                                "clubId": CLUBS["green"], "itemIds": [s2_item], "authorized": True}, new_key()),
                "旧版 itemIds[]+authorized+clubId 单值请求仍可保存")
    list2 = legacy["listId"]
    r2 = rows(f"SELECT authorized,club_id,active_item_id,status FROM departure_item WHERE list_id={list2} AND item_id={s2_item}")[0]
    check.ok(r2[0] == "1" and int(r2[1]) == CLUBS["green"] and int(r2[2]) == s2_item and r2[3] == "0", "旧版单值请求落为明细授权与社团")
    # Repeat same item in another list is rejected (active_item_id unique).
    code(s2.post("/api/departure/save", {"name": "重复占用在册物品", "deadline": fmt_dt(now + timedelta(days=12)),
                                         "clubId": CLUBS["green"], "itemIds": [s2_item], "authorized": False}, new_key()), 2005,
         "同一物品已在其他有效清单中再次加入返回2005")
    # Editing: change s2's item authorization from green to help and add a second item for green.
    s2_add = new_item("m4_s2", category=11, spec="M4-DEP-EDIT", title="编辑新增的物品")
    edit_body = {"listId": list2, "name": "旧版兼容清单-已编辑", "deadline": fmt_dt(now + timedelta(days=12)),
                 "items": [{"itemId": s2_item, "authorized": True, "clubId": CLUBS["help"]},
                           {"itemId": s2_add, "authorized": True, "clubId": CLUBS["green"]}]}
    edited = ok(s2.post("/api/departure/save", edit_body, new_key()), "编辑清单：改派第一件社团并新增第二件不同社团")
    check.ok(edited["listId"] == list2 and edited["itemCount"] == 2 and edited["authorizedCount"] == 2, "编辑后清单明细数量2")
    ed = {int(r[0]): (r[1], int(r[2]), int(r[3]), r[4]) for r in rows(f"SELECT item_id,authorized,club_id,active_item_id,status FROM departure_item WHERE list_id={list2} AND is_deleted=0")}
    check.ok(ed[s2_item] == ("1", CLUBS["help"], s2_item, "0") and ed[s2_add] == ("1", CLUBS["green"], s2_add, "0"),
             "编辑后旧明细改派爱心助学社、新明细归绿色循环社")

    # 7/3/1 day reminders via real scheduled job, each event once even after repeated scans.
    reminder_lists = {}
    for days in (7, 3, 1, 2, 6):
        rid = insert(f"""INSERT INTO departure_list(user_id,name,deadline,status,created_at,updated_at,is_deleted)
            VALUES ({USERS['m4_s1']},'QA提醒-剩{days}天','{fmt_dt(now + timedelta(days=days))}',0,NOW(),NOW(),0)""")
        reminder_lists[days] = rid
    def reminder_events(days):
        rid = reminder_lists[days]
        return int(scalar(f"SELECT COUNT(*) FROM notify_outbox WHERE event_key='departure:remind:{rid}:{days}' AND user_id={USERS['m4_s1']}"))
    wait_until(lambda: all(reminder_events(d) == 1 for d in (7, 3, 1)), "7/3/1天离校提醒写入 outbox", timeout=12)
    check.ok(all(reminder_events(d) == 1 for d in (7, 3, 1)), "到期前7/3/1天各登记一条提醒给本人")
    check.ok(reminder_events(2) == 0 and reminder_events(6) == 0, "非7/3/1天不提醒")
    time.sleep(2.2)
    check.ok(all(reminder_events(d) == 1 for d in (7, 3, 1)), "定时轮询重复扫描提醒不重复（event_key唯一）")
    for d in (7, 3, 1):
        delivered = wait_until(lambda d=d: int(scalar(f"SELECT COUNT(*) FROM notify WHERE event_key='departure:remind:{reminder_lists[d]}:{d}' AND user_id={USERS['m4_s1']}")), f"提醒{d}天站内信投递", timeout=8)
        check.eq(delivered, 1, f"{d}天提醒最终投递为一条站内通知")

    # Due processing of the mixed-authorization list.
    sql(f"UPDATE departure_list SET deadline='{fmt_dt(now - timedelta(minutes=2))}' WHERE id={list1}")
    wait_until(lambda: scalar(f"SELECT status FROM departure_list WHERE id={list1}") == "1", "混合授权清单到期处理完成", timeout=12)
    check.eq(int(scalar(f"SELECT status FROM departure_list WHERE id={list1}")), 1, "到期处理完成 list.status=1（已处理）")
    after = {int(r[0]): r for r in rows(f"SELECT id,item_id,status,IFNULL(active_item_id,0),club_id FROM departure_item WHERE list_id={list1} AND is_deleted=0")}
    di = {int(row[1]): (int(row[0]), int(row[2]), int(row[3]), int(row[4]) if row[4] not in ("", "NULL") else 0) for row in after.values()}
    check.ok(di[d1][1] == 2 and di[d1][2] == d1, "到期：明细1已转待审 status=2 且保持 active占用")
    check.ok(di[d2][1] == 2 and di[d2][2] == d2, "到期：明细2已转待审 status=2 且保持 active占用")
    check.ok(di[d3][1] == 4 and di[d3][2] == 0, "到期：明细3未授权不转捐 status=4 且释放 active")
    donations = {int(r[0]): r for r in rows(f"SELECT departure_item_id,id,status,donor_id,club_id,active_item_id,warehouse_ref,certificate_no FROM donation WHERE departure_item_id IN ({di[d1][0]},{di[d2][0]},{di[d3][0]})")}
    check.ok(set(donations) == {di[d1][0], di[d2][0]}, "每件已授权且符合范围物品各生成一笔待审快捐；未授权不生成")
    don_d1, don_d2 = donations[di[d1][0]][1], donations[di[d2][0]][1]
    check.ok(donations[di[d1][0]][2] == "0" and donations[di[d1][0]][4] == str(CLUBS["green"]) and donations[di[d1][0]][5] == str(d1),
             "明细1生成的待审快捐归属绿色循环社、active_item_id=物品1")
    check.ok(donations[di[d2][0]][2] == "0" and donations[di[d2][0]][4] == str(CLUBS["help"]) and donations[di[d2][0]][5] == str(d2),
             "明细2生成的待审快捐归属爱心助学社，逐件社团生效")
    for iid, don in ((d1, int(don_d1)), (d2, int(don_d2))):
        it = db_item(iid)
        check.ok(it["status"] == 2 and it["lockType"] == "donation" and it["lockRefId"] == don, f"物品{iid}被对应离校捐赠条件锁定")
    check.ok(db_item(d3)["status"] == 1 and db_item(d3)["lockType"] == "", "未授权物品3仍在售无锁")
    # Re-scanning must not create duplicates.
    time.sleep(2.3)
    check.eq(int(scalar(f"SELECT COUNT(*) FROM donation WHERE departure_item_id IN ({di[d1][0]},{di[d2][0]},{di[d3][0]})")), 2,
             "重复定时扫描不重复建快捐（每明细至多一笔）")
    check.eq(int(scalar(f"SELECT COUNT(*) FROM activity WHERE 1=0")), 0, "noop sanity") if False else None

    # Rejection reminder to donor and status3/反占用释放, then repeated scans still no re-creation.
    rejected = ok(CLIENT["m4_club2"].post("/api/donation/audit", {"donationId": int(don_d2), "pass": False, "remark": "雨浸破损，不符合接收条件"},
                                                   new_key()), "爱心助学社拒收离校转捐待审")
    check.eq(rejected["status"], 3, "离校来源快捐被拒收 status=3")
    check.ok(db_donation(int(don_d2))["status"] == 3 and db_item(d2)["status"] == 1 and db_item(d2)["lockType"] == "",
             "拒收后物品2恢复在售并释放占用")
    wait_until(lambda: rows(f"SELECT status,active_item_id FROM departure_item WHERE id={di[d2][0]}")[0] == ["3", "NULL"], "离校明细2拒收状态", timeout=5)
    check.ok(rows(f"SELECT status,active_item_id FROM departure_item WHERE id={di[d2][0]}")[0] == ["3", "NULL"], "拒收后离校明细2 status=3 拒收待本人处理、active置空")
    event_key = f"donation:reject:{don_d2}:{USERS['m4_s1']}"
    wait_until(lambda: int(scalar(f"SELECT COUNT(*) FROM notify WHERE event_key='{event_key}' AND user_id={USERS['m4_s1']}")) == 1,
               "离校拒收通知本人", timeout=8)
    notice = rows(f"SELECT notify_type,title,content FROM notify WHERE event_key='{event_key}' AND user_id={USERS['m4_s1']}")[0]
    check.ok(notice[0] == "departure" and "拒收" in notice[1] and "本人" in notice[2], "拒收提醒发给捐赠人本人，文案提示另行处理", notice)
    time.sleep(2.0)
    check.eq(int(scalar(f"SELECT COUNT(*) FROM donation WHERE departure_item_id={di[d2][0]}")), 1, "拒收后定时重扫不再为同一明细建新待审")
    check.eq(int(scalar(f"SELECT status FROM departure_item WHERE id={di[d2][0]}")), 3, "拒收明细保持status=3不被重扫覆盖")
    # d1 donation still waiting; receiving it would mark detail traded. Leave pending to not interfere certificate assertions? optional receive by club1:
    approved_d1 = ok(CLIENT["m4_club1"].post("/api/donation/audit", {"donationId": int(don_d1), "pass": True}, new_key()),
                     "绿色循环社审核通过离校转捐1，转待收货")
    check.ok(approved_d1["status"] == 1 and db_item(d1)["status"] == 2, "审核通过后离校转捐1仍保持物品锁定，待实际收货")
    recv = ok(CLIENT["m4_club1"].post("/api/donation/receive", {"donationId": int(don_d1)}, new_key()), "绿色循环社接收离校转捐1实物入库")
    check.eq(recv["status"], 2, "离校转捐1入库成功")
    check.eq(rows(f"SELECT status,active_item_id FROM departure_item WHERE id={di[d1][0]}")[0], ["1", "NULL"], "入库后离校明细1转为已流转1并释放 active")
    check.ok(db_item(d1)["status"] == 3 and db_item(d1)["lockType"] == "", "离校转捐1对应物品已完成")

    # Ineligible due cases: paused club, out-of-scope category, off-shelf, reserved/order lock.
    e_un = new_item("m4_s2", category=11, spec="M4-DEP-E1", title="到期未授权")
    e_paused = new_item("m4_s2", category=4, spec="M4-DEP-E2", title="到期社团停收")
    e_scope = new_item("m4_s2", category=2, spec="M4-DEP-E3", title="到期范围不符")
    e_shelf = new_item("m4_s2", category=11, spec="M4-DEP-E4", title="到期已下架")
    e_lock = new_item("m4_s2", category=11, spec="M4-DEP-E5", title="到期已有预约占用")
    in_body = {"name": "到期不符合条件复查清单", "deadline": fmt_dt(now + timedelta(days=11)), "items": [
        {"itemId": e_un, "authorized": False},
        {"itemId": e_paused, "authorized": True, "clubId": CLUBS["help"]},
        {"itemId": e_scope, "authorized": True, "clubId": CLUBS["green"]},
        {"itemId": e_shelf, "authorized": True, "clubId": CLUBS["green"]},
        {"itemId": e_lock, "authorized": True, "clubId": CLUBS["green"]}]}
    in_saved = ok(s2.post("/api/departure/save", in_body, new_key()), "保存到期复查条件组合清单")
    list3 = in_saved["listId"]
    check.ok(in_saved["itemCount"] == 5 and in_saved["authorizedCount"] == 4, "条件组合清单5件中4件授权")
    sql(f"UPDATE club SET status=0 WHERE id={CLUBS['help']}; UPDATE item SET status=4 WHERE id={e_shelf}; UPDATE item SET status=2,lock_type='order',lock_ref_id=731 WHERE id={e_lock}; UPDATE departure_list SET deadline='{fmt_dt(now - timedelta(minutes=1))}' WHERE id={list3}")
    try:
        wait_until(lambda: scalar(f"SELECT status FROM departure_list WHERE id={list3}") == "1", "不合格明细复查完成", timeout=12)
        in_details = {int(r[0]): r for r in rows(f"SELECT item_id,status,IFNULL(active_item_id,0) FROM departure_item WHERE list_id={list3} AND is_deleted=0")}
        check.ok(all(in_details[i][1] == "4" and in_details[i][2] == "0" for i in (e_un, e_paused, e_scope, e_shelf, e_lock)),
                 "未授权/社团停收/范围不符/已下架/已被预约锁定 → 明细status=4且释放active")
        check.eq(int(scalar(f"SELECT COUNT(*) FROM donation d JOIN departure_item di ON di.id=d.departure_item_id WHERE di.list_id={list3}")), 0,
                 "不合格明细绝不强行生成快捐")
        for iid, expected in ((e_un, 1), (e_paused, 1), (e_scope, 1), (e_shelf, 4), (e_lock, 2)):
            check.eq(db_item(iid)["status"], expected, f"不合格复查不改动物品{iid}原状态{expected}")
        ids_auth = [int(scalar(f"SELECT id FROM departure_item WHERE list_id={list3} AND item_id={iid}")) for iid in (e_paused, e_scope, e_shelf, e_lock)]
        notified = sum(1 for did in ids_auth if int(scalar(f"SELECT COUNT(*) FROM notify_outbox WHERE event_key='departure:ineligible:{did}' AND user_id={USERS['m4_s2']}")) == 1)
        check.eq(notified, 4, "4件已授权但不合格的明细各提醒本人一次")
        un_did = int(scalar(f"SELECT id FROM departure_item WHERE list_id={list3} AND item_id={e_un}"))
        check.eq(int(scalar(f"SELECT COUNT(*) FROM notify_outbox WHERE event_key='departure:ineligible:{un_did}'")), 0, "未授权明细不产生不合格通知")
    finally:
        sql(f"UPDATE club SET status=1 WHERE id={CLUBS['help']}")
    check.eq(int(scalar(f"SELECT status FROM club WHERE id={CLUBS['help']}")), 1, "恢复爱心助学社接收状态")

    # Closing before deadline cancels future automatic donation and releases detail occupancy.
    close_item = new_item("m4_s1", category=11, spec="M4-DEP-CLOSE", title="关闭后不再自动转捐")
    cl = ok(s1.post("/api/departure/save", {"name": "关闭后禁止转捐清单", "deadline": fmt_dt(now + timedelta(days=9)), "items": [
        {"itemId": close_item, "authorized": True, "clubId": CLUBS["green"]}]}, new_key()), "创建用于提前关闭的清单")
    close_id = cl["listId"]
    close_detail = int(scalar(f"SELECT id FROM departure_item WHERE list_id={close_id}"))
    close_reason = "联调关闭：联系人手机13812345678，邮箱parent@example.com，学号202612345678"
    close_key = new_key("dep-close")
    closed = ok(s1.post("/api/departure/close", {"listId": close_id, "reason": close_reason}, close_key), "API-104 清单所有者提前关闭清单")
    check.ok(closed["listId"] == close_id and closed["status"] == 2, "关闭后返回 status=2")
    drow = rows(f"SELECT status,active_item_id FROM departure_item WHERE id={close_detail}")[0]
    check.ok(drow[0] == "0" and drow[1] == "NULL", "关闭释放未生成申请明细的 active_item_id")
    check.ok(db_item(close_item)["status"] == 1 and db_item(close_item)["lockType"] == "", "关闭后物品仍可正常在售")
    replay = ok(s1.post("/api/departure/close", {"listId": close_id, "reason": close_reason}, close_key), "关闭清单同键同参重放成功")
    check.eq(replay["status"], 2, "关闭重放返回原关闭结果")
    code(s1.post("/api/departure/close", {"listId": close_id}, new_key()), 2005, "已关闭清单换键再次关闭2005")
    check.eq(int(scalar(f"SELECT status FROM departure_list WHERE id={close_id}")), 2, "关闭幂等重放/再次拒绝后状态仍为2")
    audit_summary = scalar(f"SELECT summary FROM oper_log WHERE operation='departure.close' AND biz_id={close_id} ORDER BY id DESC LIMIT 1")
    check.ok(audit_summary is not None and "13812345678" not in audit_summary and "parent@example.com" not in audit_summary
             and "202612345678" not in audit_summary and "已脱敏" in audit_summary,
             "关闭审计摘要脱敏：手机号/邮箱/学号原文不落库", audit_summary)
    log_path = Path(os.environ.get("M4_APP_LOG", r"D:\dsh\_m4_runtime\app.log"))
    if log_path.is_file():
        applog = log_path.read_text(encoding="utf-8", errors="replace")
        check.ok("13812345678" not in applog and "parent@example.com" not in applog and close_reason not in applog,
                 "应用日志不记录关闭原因原文")
    # Even once its deadline passes, a closed list must not convert.
    sql(f"UPDATE departure_list SET deadline='{fmt_dt(now - timedelta(minutes=1))}' WHERE id={close_id}")
    time.sleep(2.3)
    check.eq(int(scalar(f"SELECT status FROM departure_item WHERE id={close_detail}")), 0, "关闭清单到期后明细不被扫描处理")
    check.eq(int(scalar(f"SELECT COUNT(*) FROM donation WHERE departure_item_id={close_detail}")), 0, "关闭后到期也不再生成自动转捐申请")
    check.eq(db_item(close_item)["status"], 1, "关闭后到期物品仍在售无锁")
    return {**state, "departureMixed": list1, "departureClosed": close_id}


def test_review_rule_02(state):
    print("\n[规则02] 跨单好评防刷：7×24h、保存不加分/满168h可加、未加分不重置、反向独立、普单/三人组、并发+3唯一")
    r, t = CLIENT["m4_s8"], CLIENT["m4_s9"]
    r_id, t_id = USERS["m4_s8"], USERS["m4_s9"]
    now = datetime.now().replace(microsecond=0)

    def completed_order(from_user, to_user, tag, finished=None, status=3):
        if status == 3 and finished is None:
            finished = now
        it = new_item(from_user, spec=f"M4-REV-{tag}", title=f"评价样本订单-{tag}", status=status)
        return insert_order(it, 30, "consign", status, finished, finished, from_user=from_user, to_user=to_user)

    o1 = completed_order("m4_s8", "m4_s9", "O1")
    o2 = completed_order("m4_s8", "m4_s9", "O2")
    o3 = completed_order("m4_s8", "m4_s9", "O3")
    o4 = completed_order("m4_s8", "m4_s9", "O4")
    base_score_t = int(scalar(f"SELECT credit_score FROM user WHERE id={t_id}"))
    base_score_r = int(scalar(f"SELECT credit_score FROM user WHERE id={r_id}"))
    check.eq(base_score_t, 100, "好评防刷测试前被评价人初始100分")
    key1 = new_key("review")
    body1 = {"orderId": o1, "rating": 4, "tags": ["准时", "诚信"], "content": "如约面交，物品与说明一致。"}
    first = ok(r.post("/api/review/submit", body1, key1), "普通单参与方在完成后7天内提交4星好评")
    check.ok(first["rating"] == 4 and first["tags"] == ["准时", "诚信"] and first["content"] == body1["content"]
             and first["reviewerAlias"] == "m4student08" and first["createdAt"] is not None,
             "评价响应返回公开视图 rating/tags/content/reviewerAlias/createdAt，无内部身份", first)
    rev1 = rows(f"SELECT id,order_id,swap_group_id,from_user_id,to_user_id,rating,tags_json,content FROM review WHERE order_id={o1}")[0]
    review1 = int(rev1[0])
    check.ok(rev1[1] == str(o1) and rev1[2] == "NULL" and int(rev1[3]) == r_id and int(rev1[4]) == t_id and int(rev1[5]) == 4,
             "评价落库评价人/被评价人由服务端推导，标签与内容已保存")
    good1 = rows(f"SELECT user_id,rule_code,delta,biz_type,biz_id,event_key,created_at FROM credit_log WHERE event_key='credit:review:{review1}'")
    check.ok(len(good1) == 1 and int(good1[0][0]) == t_id and good1[0][1] == "good_review" and int(good1[0][2]) == 3
             and good1[0][3] == "review" and int(good1[0][4]) == review1,
             "首次4星好评给被评价人记+3，事件键credit:review:{reviewId}与业务一致")
    check.eq(int(scalar(f"SELECT credit_score FROM user WHERE id={t_id}")), base_score_t + 3, "被评价人积分余额100→103")
    # Idempotent replay and duplicate/different payload semantics.
    replay = ok(r.post("/api/review/submit", body1, key1), "评价同键同参重放成功")
    check.ok(replay["rating"] == 4 and replay["content"] == body1["content"], "评价重放返回初次成功响应")
    check.eq(int(scalar(f"SELECT COUNT(*) FROM review WHERE order_id={o1}")), 1, "评价重放不重复保存")
    check.eq(int(scalar(f"SELECT credit_score FROM user WHERE id={t_id}")), base_score_t + 3, "评价重放不重复加分")
    code(r.post("/api/review/submit", {**body1, "rating": 5}, key1), 2028, "评价同键异参返回2028")
    code(r.post("/api/review/submit", body1, new_key()), 2009, "同一单同一评价人换键重复评价返回2009")
    check.eq(int(scalar(f"SELECT COUNT(*) FROM credit_log WHERE user_id={t_id} AND rule_code='good_review'")), 1, "重复评价既无新评价也无新积分流水")
    # Input and authorization guards.
    code(r.post("/api/review/submit", {"rating": 5}, new_key()), 1001, "orderId/swapGroupId 都不传返回1001")
    code(r.post("/api/review/submit", {"orderId": o2, "swapGroupId": 1, "rating": 5}, new_key()), 1001, "orderId/swapGroupId 同时传返回1001")
    code(r.post("/api/review/submit", {"orderId": o2, "rating": 0}, new_key()), 1001, "评分0越界返回1001")
    code(r.post("/api/review/submit", {"orderId": o2, "rating": 6}, new_key()), 1001, "评分6越界返回1001")
    code(CLIENT["m4_s1"].post("/api/review/submit", {"orderId": o2, "rating": 5}, new_key()), 1003, "非该订单参与方不能评价1003")
    code(r.post("/api/review/submit", {"orderId": 999999, "rating": 5}, new_key()), 1006, "不存在订单评价返回1006")
    pending = completed_order("m4_s8", "m4_s9", "PENDING", status=2)
    code(r.post("/api/review/submit", {"orderId": pending, "rating": 5}, new_key()), 2005, "未完成订单不能评价2005")
    expired = completed_order("m4_s8", "m4_s9", "EXPIRED", finished=now - timedelta(days=7, minutes=1))
    code(r.post("/api/review/submit", {"orderId": expired, "rating": 5}, new_key()), 2010, "完成后超过7天评价返回2010")
    check.eq(int(scalar(f"SELECT COUNT(*) FROM review WHERE order_id IN ({pending},{expired})")), 0, "未完成/超期评价均不落库")

    # 167:59:59 after the last actual credit -> good review is saved but gets no points.
    sql(f"UPDATE credit_log SET created_at=DATE_SUB(NOW(), INTERVAL 604799 SECOND) WHERE event_key='credit:review:{review1}'")
    second = ok(r.post("/api/review/submit", {"orderId": o2, "rating": 5, "content": "第二次好评，但还在防刷窗口内"}, new_key()),
                "距上次实际加分167:59:59时提交好评：评价仍然保存成功")
    rev2 = int(scalar(f"SELECT id FROM review WHERE order_id={o2}"))
    check.ok(second["rating"] == 5 and rev2 > 0, "未满168小时的好评正常落库")
    check.eq(int(scalar(f"SELECT COUNT(*) FROM credit_log WHERE event_key='credit:review:{rev2}'")), 0, "未满168小时的好评不产生加分流水")
    check.eq(int(scalar(f"SELECT COUNT(*) FROM credit_log WHERE user_id={t_id} AND rule_code='good_review' AND delta>0")), 1, "未满窗口仍只有前一笔实际加分")
    check.eq(int(scalar(f"SELECT credit_score FROM user WHERE id={t_id}")), base_score_t + 3, "未满窗口被评价人积分不变")

    # 168:00:00 since last actual credit -> can add again; the uncredited review did not reset the window.
    sql(f"UPDATE credit_log SET created_at=DATE_SUB(NOW(), INTERVAL 168 HOUR) WHERE event_key='credit:review:{review1}'")
    third = ok(r.post("/api/review/submit", {"orderId": o3, "rating": 5, "content": "满七天后再次好评"}, new_key()),
               "距上次实际加分满168:00:00（此前未加分评价不重置窗口）再次好评成功")
    rev3 = int(scalar(f"SELECT id FROM review WHERE order_id={o3}"))
    check.eq(int(scalar(f"SELECT COUNT(*) FROM credit_log WHERE event_key='credit:review:{rev3}' AND delta=3")), 1, "满168小时后的好评新增一笔+3流水")
    check.eq(int(scalar(f"SELECT credit_score FROM user WHERE id={t_id}")), base_score_t + 6, "被评价人积分103→106；未加分评价未重置窗口")
    # A non-good review inside/outside window is saved without credit.
    fourth = ok(r.post("/api/review/submit", {"orderId": o4, "rating": 3, "content": "中评不加分"}, new_key()),
                "3星中评保存成功")
    rev4 = int(scalar(f"SELECT id FROM review WHERE order_id={o4}"))
    check.eq(int(scalar(f"SELECT COUNT(*) FROM credit_log WHERE event_key='credit:review:{rev4}'")), 0, "3星中评不产生加分流水")
    check.eq(int(scalar(f"SELECT credit_score FROM user WHERE id={t_id}")), base_score_t + 6, "非好评不改变积分，不创建空流水")
    # Reverse direction is independent: B -> A still earns +3 for A while A -> B is in its window.
    reverse = ok(t.post("/api/review/submit", {"orderId": o1, "rating": 5, "content": "对方准时守约"}, new_key()),
                 "同一普通单的对方（反向评价者）提交5星好评")
    rev_back = int(scalar(f"SELECT id FROM review WHERE order_id={o1} AND from_user_id={t_id}"))
    check.ok(int(scalar(f"SELECT to_user_id FROM review WHERE id={rev_back}")) == r_id, "反向评价被评价人推导为原评价人")
    check.eq(int(scalar(f"SELECT COUNT(*) FROM credit_log WHERE event_key='credit:review:{rev_back}' AND user_id={r_id} AND delta=3")), 1,
             "反方向独立计算：给原评价人+3，不受其作为评价人的窗口影响")
    check.eq(int(scalar(f"SELECT credit_score FROM user WHERE id={r_id}")), base_score_r + 3, "原评价人积分100→103")
    check.eq(int(scalar(f"SELECT credit_score FROM user WHERE id={t_id}")), base_score_t + 6, "反向评价不给被评价人重复加分")

    # Three-party group: each member evaluates only the provider of the item they receive.
    givers = ["m4_s5", "m4_s6", "m4_s7"]
    g_items = [new_item(u, spec=f"M4-REV-SWAP-{i}", title=f"三人组评价物品{i}", status=3) for i, u in enumerate(givers)]
    group_id = insert(f"""INSERT INTO swap_group(group_no,campus,status,finished_at,created_at,updated_at,is_deleted)
        VALUES ('M4REVSWAP-{uuid.uuid4().hex[:14]}','main',3,NOW(),NOW(),NOW(),0)""")
    for i, u in enumerate(givers):
        sql(f"""INSERT INTO swap_member(group_id,user_id,give_item_id,receive_item_id,confirmed,appointment_ok,is_deleted)
            VALUES ({group_id},{USERS[u]},{g_items[i]},{g_items[(i + 1) % 3]},1,1,0)""")
    expected_provider = {"m4_s5": "m4_s6", "m4_s6": "m4_s7", "m4_s7": "m4_s5"}
    for u in givers:
        provider_name = expected_provider[u]
        provider_id = USERS[provider_name]
        before_score = int(scalar(f"SELECT credit_score FROM user WHERE id={provider_id}"))
        data = ok(CLIENT[u].post("/api/review/submit", {"swapGroupId": group_id, "rating": 5, "content": "三人换物守约"}, new_key()),
                  f"三人组成员{u}评价其收到物品的供给方")
        rid = int(scalar(f"SELECT id FROM review WHERE swap_group_id={group_id} AND from_user_id={USERS[u]}"))
        info = rows(f"SELECT order_id,to_user_id FROM review WHERE id={rid}")[0]
        check.ok(info[0] == "NULL" and int(info[1]) == provider_id, f"{u} 的 swap 评价只指向供给方{provider_name}")
        check.eq(int(scalar(f"SELECT credit_score FROM user WHERE id={provider_id}")), before_score + 3, f"三人组好评给供给方{provider_name}+3")
    code(CLIENT["m4_s5"].post("/api/review/submit", {"swapGroupId": group_id, "rating": 5}, new_key()), 2009, "三人组成员同一组重复评价2009")
    code(CLIENT["m4_s1"].post("/api/review/submit", {"swapGroupId": group_id, "rating": 5}, new_key()), 1003, "非三人组成员不能评价该组1003")

    # Public list returns only public summary fields and filters by evaluated user.
    listed = ok(CLIENT["guest"].get(f"/api/review/list?targetUserId={t_id}&page=1&pageSize=10"), "公开评价列表按被评价人筛选")
    check.ok(listed["total"] >= 4 and len(listed["list"]) == min(10, listed["total"]), "评价列表分页字段/总数正确")
    check.ok(all(set(x) == {"rating", "tags", "content", "reviewerAlias", "createdAt"} for x in listed["list"]),
             "仅公开摘要 rating/tags/content/reviewerAlias/createdAt，不泄露内部用户ID/真实姓名", listed["list"])
    check.ok(all(x["reviewerAlias"] == "m4student08" for x in listed["list"]) and any(x["rating"] == 3 for x in listed["list"])
             and any(x["tags"] == ["准时", "诚信"] for x in listed["list"]), "公开评价含脱敏代号、评分、标签，并保留已保存的未加分好评/中评")
    listed_r = ok(CLIENT["guest"].get(f"/api/review/list?targetUserId={r_id}&page=1&pageSize=10"), "原评价人的公开评价列表")
    check.ok(listed_r["total"] == 1 and listed_r["list"][0]["rating"] == 5 and listed_r["list"][0]["reviewerAlias"] == "m4student09",
             "反向评价独立展示")
    code(CLIENT["guest"].get("/api/review/list?targetUserId=0"), 1001, "评价列表 targetUserId 非正返回1001")

    # Concurrency: two same-direction good reviews on two completed orders, separate sessions/keys, serial via target user lock.
    ca = completed_order("m4_s10", "m4_s11", "CONC-A")
    cb = completed_order("m4_s10", "m4_s11", "CONC-B")
    target_id = USERS["m4_s11"]
    before_conc = int(scalar(f"SELECT credit_score FROM user WHERE id={target_id}"))
    worker_clients = [Client("m4_s10"), Client("m4_s10")]
    barrier = threading.Barrier(2)
    replies = {}
    failures = []
    def reviewer(i, order_id):
        try:
            barrier.wait(timeout=10)
            replies[i] = worker_clients[i].post("/api/review/submit", {"orderId": order_id, "rating": 5, "content": f"并发同向好评{i}"}, new_key())
        except Exception as exc:  # noqa: BLE001
            failures.append(repr(exc))
    threads = [threading.Thread(target=reviewer, args=(0, ca)), threading.Thread(target=reviewer, args=(1, cb))]
    for th in threads: th.start()
    for th in threads: th.join(timeout=40)
    check.ok(not failures and len(replies) == 2 and all(x["code"] == 0 for x in replies.values()),
             "同一评价人对同一被评价人的两条并发同向好评均成功返回", {"errors": failures, "replies": replies})
    check.eq(int(scalar(f"SELECT COUNT(*) FROM review WHERE order_id IN ({ca},{cb}) AND from_user_id={USERS['m4_s10']} AND to_user_id={target_id}")), 2,
             "并发两条同向好评均保留（两条review）")
    check.eq(int(scalar(f"SELECT COUNT(*) FROM credit_log WHERE user_id={target_id} AND rule_code='good_review' AND delta=3")), 1,
             "并发两条同向好评仅一笔+3积分流水（uk_credit_event + 被评价人user行锁串行）")
    check.eq(int(scalar(f"SELECT credit_score FROM user WHERE id={target_id}")), before_conc + 3, "并发后被评价人只加3分")
    return {**state, "reviewOrders": [o1, o2, o3, o4], "swapReviewGroup": group_id}


if __name__ == "__main__":
    try:
        setup_fixtures()
        state = test_donation_application_and_audit()
        state = test_receipt_certificate_and_ledger(state)
        state = test_activity(state)
        state = test_stats_and_market(state)
        state = test_departure(state)
        state = test_review_rule_02(state)
        OUTPUT.parent.mkdir(parents=True, exist_ok=True)
        OUTPUT.write_text(json.dumps({"checksPassed": check.passed, "state": state}, ensure_ascii=False, indent=2), encoding="utf-8")
        print(f"\nRESULT PASSED: {check.passed} checks, 0 failed")
    except Exception:
        traceback.print_exc()
        print(f"\nRESULT FAILED (passed={check.passed}, failed={check.failed})")
        sys.exit(1)
