const assert = require("node:assert/strict");


const { chromium } = require(process.env.PLAYWRIGHT_MODULE || "playwright");

const base = process.env.CAMPUS_UI_QA_URL;
const password = process.env.CAMPUS_UI_QA_PASSWORD;
const executablePath = process.env.CAMPUS_UI_QA_BROWSER_EXE;
assert(base && /^http:\/\/127[.]0[.]0[.]1:\d+$/.test(base) && password && executablePath, "Missing browser QA environment variables");

async function result(request, path, code, options) {
    const response = options ? await request.post(base + path, options) : await request.get(base + path);
    assert.equal(response.status(), 200, path);
    assert.match(response.headers()["content-type"], /^application\/json/i, path);
    const parsed = await response.json();
    assert.equal(parsed.code, code, JSON.stringify({ path, code: parsed.code, msg: parsed.msg }));
    return parsed.data;
}

async function checkResponse(page, route, selector) {
    const response = await page.goto(base + route);
    assert.equal(response.status(), 200, route);
    assert.match(response.headers()["content-type"], /^text\/html/i, route);
    await page.locator(selector).first().waitFor();
}

async function login(page, name, next) {
    await checkResponse(page, "/pages/login?" + new URLSearchParams({ next }), "#login-form");
    const guestToken = await page.locator('meta[name="csrf-token"]').getAttribute("content");
    assert.match(guestToken, /^[A-Za-z0-9_-]{43}$/);
    await page.locator("#username").fill(name);
    await page.locator("#password").fill(password);
    const request = page.waitForRequest(req => req.url().endsWith("/api/login"));
    await page.locator("#login-form button").click();
    const headers = (await request).headers();
    assert.equal(headers["x-csrf-token"], guestToken);
    await page.waitForURL(base + next);
    const nextToken = await page.locator('meta[name="csrf-token"]').getAttribute("content");
    assert.match(nextToken, /^[A-Za-z0-9_-]{43}$/);
    assert.notEqual(nextToken, guestToken);
    return { guestToken, nextToken };
}


// Only against a fresh, disposable local database with demo.sql and release-fixtures.sql.
const crypto = require("node:crypto");

(async () => {
    const browser = await chromium.launch({executablePath, headless:true});
    const errors = [];
    try {
        async function user(name, next) {
            const page = await browser.newPage();
            page.setDefaultTimeout(10000);
            page.on("pageerror", error => errors.push(error.name));
            const {nextToken} = await login(page, name, next);
            page.send = (path, data) => result(page.request, "/api/"+path, 0, {
                data, headers:{"X-CSRF-Token":nextToken, "Idempotency-Key":crypto.randomUUID()}
            });
            return page;
        }
        const a = await user("demo_a","/pages/profile");
        const b = await user("demo_b","/pages/profile");
        const admin = await user("demo_admin","/pages/dashboard");
        await checkResponse(admin, "/pages/admin/audit", "[data-demand-pass]");
        const audit = admin.locator("[data-demand-audit-root]");
        assert.equal(await audit.locator("[data-demand-pass]").count(),20);
        await audit.getByText("下一页").click();
        await audit.locator("[data-demand-pass='21']").click();
        await audit.getByText("第 1 / 1 页").waitFor();
        await audit.locator("[data-demand-pass='1']").click();
        await audit.getByText("19 条待审").waitFor();
        await checkResponse(a, "/pages/modules/demand", "#community-list article");
        assert.equal(await a.locator("article").filter({hasText:"数学分析"}).getByText("响应").count(),0);
        await a.locator("[data-tab=mine]").click();
        await a.locator("#community-pages").getByText("下一页").click();
        await a.locator("#community-pages").getByText("2 / 2").waitFor();
        await checkResponse(a, "/pages/modules/skill", "#community-list article");
        const mine = a.locator("article").filter({hasText:"周末在图书馆"});
        await mine.getByText("编辑").waitFor();
        assert.equal(await mine.getByText("发起邀约").count(),0);
        await checkResponse(b, "/pages/modules/skill", "#community-list article");
        await b.locator("article").filter({hasText:"周末在图书馆"}).getByText("发起邀约").waitFor();
        const club = await user("demo_club","/pages/ledger");
        await club.locator("[data-ledger-count]").getByText("暂无入库记录",{exact:false}).waitFor();
        console.log("PASS ownership, pagination, last row, ledger");
        const {orderId} = await a.send("order/create",{itemId:204,tradeMode:"consign"});
        await b.send("order/confirm",{orderId,agreedPrice:"16.00"});
        const date = new Date(Date.now()+32*3600000).toISOString().slice(0,10);
        const slot = {orderId,appointmentAt:date+" 10:00:00",tradePlace:"lib_main"};
        await a.send("order/appoint",slot);
        await b.send("order/appoint",slot);
        await checkResponse(a,"/pages/trade","#trade");
        await a.getByText("查看详情与进度").first().click();
        const panel = a.locator("[data-progress]");
        await panel.getByText("摄像头扫码").waitFor();
        const rejected = await a.evaluate(id => {
            const parse = window.handoverScanner.parse;
            const key = {orderId:id};
            return [{orderId:id+1},{groupId:id},{orderId:id,groupId:id}].every(obj=>{
                try { parse(JSON.stringify({...obj,verifyCode:"invalid"}),key); return false; }
                catch { return true; }
            }) && parse("test-value",key,true)==="test-value"
              && parse('{"groupId":9,"verifyCode":"swap-test"}',{groupId:9})==="swap-test";
        },orderId);
        assert(rejected);
        const qr = await a.request.get(base+"/api/order/qrcode?orderId="+orderId);
        assert.equal(qr.headers()["content-type"].split(";")[0],"image/png");
        const png = await qr.body();
        await panel.locator("input[type=file]").setInputFiles({name:"order.png",mimeType:"image/png",buffer:png});
        await panel.getByText("已识别",{exact:false}).waitFor();
        await a.evaluate(() => {
            navigator.mediaDevices.getUserMedia = async () => { throw new Error("permission denied"); };
        });
        await panel.getByText("摄像头扫码").click();
        await panel.getByText("无法使用摄像头",{exact:false}).waitFor();
        await a.evaluate(async bytes => {
            const bitmap = await createImageBitmap(new Blob([new Uint8Array(bytes)],{type:"image/png"}));
            const canvas = document.createElement("canvas");
            canvas.width = bitmap.width;
            canvas.height = bitmap.height;
            navigator.mediaDevices.getUserMedia = async () => {
                const stream = canvas.captureStream(10);
                window.testTrack = stream.getVideoTracks()[0];
                const timer = setInterval(() => {
                    if (window.testTrack.readyState === "ended") clearInterval(timer);
                    else canvas.getContext("2d").drawImage(bitmap,0,0);
                },80);
                return stream;
            };
        },Array.from(png));
        await panel.getByText("摄像头扫码").click();
        await panel.getByText("已识别",{exact:false}).waitFor();
        assert(await a.evaluate(() => window.testTrack.readyState === "ended"));
        a.once("dialog", d=>d.accept());
        const response = a.waitForResponse(r=>r.url().endsWith("/api/order/verify"));
        await panel.getByText("已交接，确认核销").click();
        assert.equal((await (await response).json()).code,0);
        assert.deepEqual(errors,[]);
        console.log("PASS QR image, manual, wrong order/group, permission denial, synthetic camera, stop, verification");
    } finally { await browser.close(); }
})().catch(e=>{ console.error(e.message); process.exitCode=1; });
