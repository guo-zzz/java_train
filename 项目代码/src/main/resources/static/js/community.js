"use strict";
window.initCommunity = ({api, context, node, toast, showError, withButton}) => {
    const $ = id => document.getElementById(id);
    const get = (path, params = {}) => api("/api/" + path + "?" + new URLSearchParams(params));
    const post = (path, body) => api("/api/" + path, {method: "POST", body, operation: path + JSON.stringify(body)});
    const button = (label, task, primary = false) => {
        const b = node("button", "btn btn-sm " + (primary ? "btn-success" : "btn-outline-success"), label);
        b.type = "button";
        b.onclick = () => withButton(b, task);
        return b;
    };
    function link(label, path) {
        const a = node("a", "list-group-item list-group-item-action", label);
        a.href = context + path;
        return a;
    }
    async function contact(contextType, contextId) {
        const s = await post("chat/open", {contextType, contextId});
        location.assign(context + "/pages/modules/chat?sessionId=" + s.sessionId);
    }
    document.querySelectorAll("[data-contact]").forEach(b => {
        b.onclick = () => withButton(b, () => contact("item", +b.dataset.contact));
    });
    let discoveryRequest = 0;
    async function discover(type) {
        const request = ++discoveryRequest;
        const hot = type === "hot";
        const result = await get("item/" + type, hot ? {campus: $("hot-campus").value} : {});
        if (request !== discoveryRequest) return;
        const rows = hot ? result : result.list;
        $("discover-results").replaceChildren(...rows.map(r =>
            link([r.title, r.reason].filter(Boolean).join(" · "), "/pages/items/" + r.itemId)));
        if (!rows.length) $("discover-results").textContent = "暂无结果，试试其他分类。";
    }
    document.querySelectorAll("[data-discover]").forEach(b => {
        b.onclick = () => withButton(b, () => discover(b.dataset.discover));
    });
    $("hot-campus")?.addEventListener("change", () => discover("hot").catch(showError));
    const root = $("community");
    if (!root) return;
    const kind = root.dataset.module, student = root.dataset.student === "true";
    function updateTrail(label) {
        if (kind !== "chat") window.campusTrail?.setLeaf(label);
    }
    const list = $("community-list"), nav = $("community-nav"), pager = $("community-pages");
    const dialog = $("community-dialog"), filter = $("community-filter");
    const options = key => Array.from($("options").content.querySelector("[name=" + key + "]").options,
        o => [o.value, o.text]);
    const blank = [["", "不限"]];
    function field(form, label, name, type, value, required = false) {
        const box = node("label", "d-grid gap-1 small mb-2", label);
        const choices = Array.isArray(type);
        const input = node(choices ? "select" : type === "textarea" ? "textarea" : "input",
            choices ? "form-select" : "form-control");
        if (choices) type.forEach(([v, t]) => input.add(new Option(t, v)));
        else if (type !== "textarea") input.type = type;
        input.name = name;
        if (value != null) input.value = value;
        input.required = required;
        box.append(input);
        form.append(box);
        return input;
    }
    function modal(title) {
        const heading = node("h2", "h5", title);
        heading.id = "dialog-heading";
        const body = node("div", "mt-3");
        dialog.style.width = "min(94vw, 34rem)";
        dialog.replaceChildren(heading, button("关闭窗口", () => dialog.close()), body);
        dialog.showModal();
        return body;
    }
    function submit(form, label, action) {
        const b = node("button", "btn btn-success align-self-end mb-2", label);
        b.type = "submit";
        form.append(b);
        form.onsubmit = e => {
            e.preventDefault();
            withButton(b, async () => {
                try { await action(Object.fromEntries(new FormData(form))); }
                catch (err) {
                    if (!dialog.open) throw err;
                    let msg = form.querySelector("[role=alert]");
                    if (!msg) {
                        msg = node("p", "text-danger");
                        msg.role = "alert";
                        form.append(msg);
                    }
                    msg.textContent = err.message;
                }
            });
        };
    }
    function card(title, badge, ...lines) {
        const col = node("article", "col-12 col-md-6 col-xl-4");
        const body = node("div", "border rounded-4 p-3 h-100 d-flex flex-column text-break");
        const actions = node("div", "mt-auto d-flex flex-wrap gap-2");
        body.append(node("span", "small text-success mb-2", badge), node("h2", "h5", title));
        lines.filter(Boolean).forEach(v => body.append(node("p", "small text-secondary", v)));
        body.append(actions);
        col.append(body);
        list.append(col);
        return actions;
    }
    let tab = "list", params = {}, page = 1, revision = 0;
    async function done(path, body, next) {
        await post(path, body);
        if (dialog.open) dialog.close();
        toast("操作成功");
        await (next ? switchTab(next) : render(page));
    }
    function skillForm(r = {}) {
        const f = node("form");
        modal(r.skillId ? "编辑技能" : "发布技能").append(f);
        field(f, "技能名称", "name", "text", r.name, true).maxLength = 60;
        if (!r.skillId) field(f, "方向", "skillType", [[0,"我提供"],[1,"我需要"]]);
        field(f, "熟练程度", "proficiency", "text", r.proficiency).maxLength = 32;
        field(f, "详细说明", "description", "textarea", r.description).maxLength = 500;
        submit(f, "保存技能", data => {
            if (r.skillId) data.skillId = r.skillId;
            else data.skillType = +data.skillType;
            return done(r.skillId ? "skill/update" : "skill/publish", data, "mine");
        });
    }
    async function invite(r) {
        const rows = [];
        for (let i = 1; ; i++) {
            const result = await get("skill/list", {scope:"mine", page:i, pageSize:100});
            rows.push(...result.list.filter(s => s.status && s.skillId !== r.skillId));
            if (i >= result.pages) break;
        }
        const box = modal("邀约 · " + r.name);
        if (!rows.length) {
            box.append("请先发布一项可交换的技能。");
            return;
        }
        const f = node("form");
        box.append(f);
        field(f, "我的技能", "offerSkillId", rows.map(s => [s.skillId,s.name]));
        field(f, "附言", "message", "textarea").maxLength = 200;
        submit(f, "发送邀约", d => done("skill/invite",
            {targetSkillId:r.skillId, offerSkillId:+d.offerSkillId, message:d.message}, "from"));
    }
    function skill(r) {
        const skillId = r.skillId;
        const a = card(r.name, (r.skillType ? "我需要" : "我提供") + (r.status ? "" : " · 已关闭"),
            r.description, [r.proficiency, r.publisherAlias].filter(Boolean).join(" · "));
        if (student && r.mine) {
            a.append(button("编辑", () => skillForm(r)), r.status ?
                button("关闭", () => done("skill/close", {skillId})) :
                button("重新开放", () => done("skill/update", {skillId,status:1})));
        } else if (student) {
            a.append(button("详情", async () => {
                const s = await get("skill/detail", {skillId});
                modal(s.name).append(node("p","text-break",s.description), s.complementHint || "暂无互补提示");
            }), button("发起邀约", () => invite(r), true));
        }
    }
    function invitation(r) {
        const invitationId = r.invitationId;
        const a = card(r.offerSkillName + " ⇄ " + r.targetSkillName,
            ["待回应","已接受","已完成","已拒绝","已取消"][r.status], r.peerAlias, r.createdAt);
        const act = action => done("skill/invitation/respond", {invitationId,action});
        if (!r.status) {
            if (tab === "to") a.append(button("接受", () => act("accept"), true), button("拒绝", () => act("reject")));
            else a.append(button("撤销邀约", () => act("cancel")));
        }
        if (r.status === 1) {
            if (tab === "to" ? r.toFinished : r.fromFinished) a.append("等待对方确认");
            else a.append(button("确认完成", () => done("skill/invitation/finish", {invitationId}), true));
        }
    }
    function demandForm(r = {}) {
        const f = node("form");
        modal(r.demandId ? "修改后重新送审" : "发布求物").append(f);
        const title = field(f, "标题（4 至 40 字）", "title", "text", r.title, true);
        title.minLength = 4;
        title.maxLength = 40;
        field(f, "分类", "categoryId", options("categories"), r.categoryId, true);
        field(f, "课程", "courseId", [["","自定义求物"], ...options("courses")], r.courseId);
        field(f, "规格（如版次）", "specKey", "text", r.specKey, true).maxLength = 120;
        field(f, "校区", "campus", options("campuses"), r.campus, true);
        for (const key of ["budgetMin","budgetMax"]) {
            const money = field(f, key === "budgetMin" ? "最低预算（元）" : "最高预算（元）", key, "number", r[key]);
            money.min = "0";
            money.step = "0.01";
        }
        field(f, "截止时间（北京时间）", "deadline", "datetime-local", r.deadline?.replace(" ","T").slice(0,16), true);
        field(f, "配件要求", "accessoryHint", "text", r.accessoryHint).maxLength = 255;
        field(f, "说明", "description", "textarea", r.description).maxLength = 500;
        submit(f, "提交审核", async d => {
            if (r.demandId) d.demandId = r.demandId;
            d.categoryId = +d.categoryId;
            d.courseId = +d.courseId || null;
            d.demandType = d.courseId ? 0 : 1;
            d.deadline = d.deadline.replace("T"," ") + ":00";
            d.budgetMin ||= null;
            d.budgetMax ||= null;
            const save = () => done(r.demandId ? "demand/update" : "demand/publish", d, "mine");
            try { await save(); } catch (e) {
                if (e.code !== 2027) throw e;
                if (confirm("发现相似需求，仍要提交吗？")) {
                    d.confirmSimilar = true;
                    await save();
                }
            }
        });
    }
    async function respond(demandId) {
        const items = await get("item/my", {status:1,pageSize:100});
        const box = modal("选择在售物品");
        if (!items.list.length) return box.append("请先发布与需求匹配的物品并等待审核。");
        const f = node("form");
        box.append(f);
        field(f, "物品", "itemId", items.list.map(i => [i.itemId,i.title]));
        field(f, "说明", "note", "text").maxLength = 120;
        submit(f, "响应求物", d => done("demand/respond", {demandId,itemId:+d.itemId,note:d.note}, "supplier"));
    }
    function report(targetType, targetId) {
        const f = node("form");
        modal("提交举报").append(f);
        field(f, "原因", "reason", "textarea", "", true).maxLength = 500;
        submit(f, "提交", d => done("report/submit", {targetType,targetId,reason:d.reason}));
    }
    function demand(r) {
        const demandId = r.demandId;
        const a = card(r.title, ["待审","求物中","已满足","已过期","已撤回","未通过"][r.status] + " · " + r.requesterAlias,
            r.specKey, r.description, "截止 " + r.deadline);
        a.append(button("详情", async () => {
            const d = await get("demand/detail", {demandId});
            const box = modal(d.title);
            [d.specKey,d.description,d.accessoryHint,d.auditRemark,
                "预算（元） " + (d.budgetMin ?? "不限") + " 至 " + (d.budgetMax ?? "不限"),
                options("campuses").find(o => o[0] === d.campus)?.[1],d.deadline]
                .filter(Boolean).forEach(t => box.append(node("p","text-break",t)));
        }));
        if (student && r.mine) {
            if (r.status < 2) a.append(button("编辑", () => demandForm(r)), button("撤回", () => {
                const reason = prompt("撤回原因（选填）");
                if (reason !== null) return done("demand/withdraw", {demandId,reason});
            }));
        } else if (student) {
            a.append(button("响应", () => respond(demandId), true),
                button("匿名咨询", () => contact("demand", demandId)), button("举报", () => report("demand", demandId)));
        }
    }
    function match(r) {
        const a = card(r.itemTitle, ["已通知","已查看","已下单","已满足","已失效"][r.status], r.demandTitle, r.reason);
        if (r.status < 2 && r.demandStatus === 1 && tab === "matches")
            a.append(link("查看物品并流转", "/pages/items/" + r.itemId + "?demandId=" + r.demandId));
    }
    async function conversation(r) {
        const sessionId = r.sessionId;
        const box = modal(r.contextTitle + " · " + r.peerAlias + (r.verified ? "（已认证）" : ""));
        const toggleBlock = button(r.blockedByMe ? "解除屏蔽" : "屏蔽", () =>
            done("chat/block", {sessionId, action: r.blockedByMe ? "unblock" : "block"}));
        if (r.blockedByMe) {
            box.append(node("p", "", "你已屏蔽对方，解除屏蔽后可继续查看会话。"), toggleBlock);
            return;
        }
        const log = node("div","overflow-auto my-2 text-break");
        log.style.maxHeight = "42vh";
        log.role = "log";
        const f = node("form");
        let cursor, busy = false;
        async function sync() {
            if (busy) return;
            busy = true;
            try {
                let more;
                do {
                    const result = await get("chat/messages", cursor ? {sessionId, afterMessageId:cursor} : {sessionId});
                    if (!box.isConnected || !dialog.open) return;
                    for (const m of result.list) {
                        const line = node("div", "p-2 mb-2 rounded bg-light");
                        line.append(node("small","text-secondary",m.senderAlias + " · " + m.createdAt),
                            node("p","mb-1",m.content));
                        if (student && m.senderAlias !== r.myAlias)
                            line.append(button("举报消息", () => report("chat_message",m.messageId)));
                        log.append(line);
                    }
                    more = result.hasMore;
                    if (result.list.length) {
                        cursor = result.nextAfterMessageId;
                        log.scrollTop = log.scrollHeight;
                        await post("chat/read", {sessionId,lastReadMessageId:cursor});
                    }
                } while (more);
            } finally { busy = false; }
        }
        box.append("我的代号 · " + r.myAlias, log, f);
        const input = field(f,"发送消息（请勿透露联系方式）","content","textarea","",true);
        input.maxLength = 1000;
        let messageKey;
        input.oninput = () => { messageKey = null; };
        submit(f,"发送",async d => {
            messageKey ||= crypto.randomUUID();
            await post("chat/send", {sessionId,content:d.content,clientMessageId:messageKey});
            input.value = "";
            messageKey = null;
            await sync();
        });
        box.append(button("刷新消息",sync), toggleBlock);
        await sync();
        const timer = setInterval(() => {
            if (!box.isConnected || !dialog.open) clearInterval(timer);
            else if (!document.hidden) sync().catch(e => { clearInterval(timer); showError(e); });
        }, 5000);
    }
    let requested = +new URLSearchParams(location.search).get("sessionId");
    function chat(r) {
        const a = card(r.contextTitle, r.peerAlias + (r.verified ? " · 已认证" : ""), "未读 " + r.unreadCount);
        a.append(button("查看会话", () => conversation(r), true));
        if (requested === r.sessionId) {
            requested = 0;
            conversation(r).catch(showError);
        }
    }
    async function render(n) {
        const current = ++revision;
        page = n;
        const p = {...params, page:n};
        let path = kind + "/list", draw = kind === "chat" ? chat : kind === "skill" ? skill : demand;
        if (tab === "mine") p.scope = "mine";
        else if (tab === "to" || tab === "from") {
            path = "skill/invitation/list";
            p.role = tab;
            draw = invitation;
        } else if (tab === "matches" || tab === "supplier") {
            path = "demand/matches";
            p.scope = tab === "matches" ? "mine" : "supplier";
            draw = match;
        } else if (tab === "hot") {
            path = "demand/hot";
            p.campus ||= "main";
            delete p.page;
            draw = r => card(r.specKey, r.unmetCount + " 人需要", "截止 " + r.deadline);
        } else if (kind === "demand") p.scope = "hot";
        list.replaceChildren();
        pager.replaceChildren();
        const result = await get(path, p);
        if (current !== revision) return;
        if (n > Math.max(result.pages, 1)) return render(Math.max(result.pages, 1));
        const rows = Array.isArray(result) ? result : result.list;
        rows.forEach(draw);
        if (!rows.length) list.append(node("p","text-secondary","暂无记录"));
        if (n > 1) pager.append(button("上一页", () => render(n-1)));
        if (result.pages) pager.append(n + " / " + result.pages);
        if (n < result.pages) pager.append(button("下一页", () => render(n+1)));
    }
    function switchTab(next) {
        tab = next;
        params = {};
        updateTrail(tabs[next]);
        nav.querySelectorAll("[data-tab]").forEach(b => {
            b.className = "btn btn-sm " + (b.dataset.tab === tab ? "btn-success" : "btn-outline-success");
        });
        filter.replaceChildren();
        if (kind !== "chat" && ["list","mine","hot"].includes(tab)) {
            const f = node("form","d-flex flex-wrap gap-2");
            filter.append(f);
            if (kind === "skill") {
                field(f,"技能名称","keyword","search");
                field(f,"方向","skillType",[...blank,[0,"提供"],[1,"需要"]]);
                field(f,"熟练程度","proficiency","text");
            } else {
                const campuses = options("campuses");
                field(f,"校区","campus",tab === "hot" ? campuses : blank.concat(campuses),tab === "hot" ? "main" : "");
                field(f,"分类","categoryId",blank.concat(options("categories")));
            }
            submit(f,"筛选",d => {
                params = Object.fromEntries(Object.entries(d).filter(([,v]) => v));
                return render(1);
            });
        }
        return render(1);
    }
    const tabs = kind === "skill" ? {list:"全部技能",mine:"我的技能",to:"收到的邀约",from:"发出的邀约"} :
        kind === "demand" ? {list:"求物广场",hot:"热门需求",mine:"我的求物",matches:"匹配物品",supplier:"我的响应"} :
        {list:"我的会话"};
    for (const [key,label] of Object.entries(tabs)) {
        if (!student && !["list","hot"].includes(key)) continue;
        const b = button(label, () => switchTab(key));
        b.dataset.tab = key;
        nav.append(b);
    }
    if (student && kind !== "chat") nav.append(kind === "skill" ?
        button("发布技能", () => skillForm(), true) : button("发布求物", () => demandForm(), true));
    switchTab("list").catch(showError);
};
