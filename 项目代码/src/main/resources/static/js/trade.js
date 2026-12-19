window.initTrade = function ({api, context, node, toast, showError, withButton, ApiError}) {
    const root = document.querySelector("#trade");
    const start = document.querySelector("[data-start-order]");
    if (!root && !start) return;

    function button(parent, label, run, style = "outline-primary") {
        const btn = node("button", "btn btn-sm me-2 mb-2 btn-" + style, label);
        btn.type = "button";
        btn.onclick = () => withButton(btn, run);
        parent.append(btn);
        return btn;
    }

    function field(parent, label, type = "text", value = "") {
        const wrap = node("label", "d-block mb-2", label);
        const input = node("input", "form-control");
        input.type = type;
        input.value = value;
        wrap.append(input);
        parent.append(wrap);
        return input;
    }

    function choice(parent, label, entries) {
        const select = node("select", "form-select mb-2");
        select.setAttribute("aria-label", label);
        for (const [value, text] of entries) select.add(new Option(text, value));
        parent.append(select);
        return select;
    }

    async function write(path, body) {
        const result = await api("/api/" + path, {method: "POST", body, operation: path + JSON.stringify(body)});
        toast("操作成功", "success");
        return result;
    }

    async function initiate() {
        const tradeMode = start.dataset.mode;
        let offer;
        if (tradeMode === "exchange") {
            const mine = await api("/api/item/my?status=1&pageSize=100");
            const choices = mine.list.filter(item => item.tradeMode === "exchange");
            if (!choices.length) {
                start.append(node("p", "", "请先发布一件可用于交换的物品。"));
                return;
            }
            offer = choice(start, "我的交换物品", choices.map(item => [item.itemId, "交出 · " + item.title]));
        }
        const message = field(start, "给物主留言（选填）");
        message.maxLength = 200;
        const demandId = new URLSearchParams(location.search).get("demandId");
        if (demandId) start.append(node("p", "", "关联求物 #" + demandId));
        button(start, "提交申请", async () => {
            await write("order/create", {itemId: Number(start.dataset.startOrder), tradeMode,
                offerItemId: offer ? Number(offer.value) : null, message: message.value,
                demandId: demandId ? Number(demandId) : null});
            location.assign(context + "/pages/trade");
        }, "primary");
    }
    if (start) {
        initiate().catch(showError);
        return;
    }

    const admin = root.dataset.admin === "true";
    const campus = root.dataset.campus;
    const list = root.querySelector("[data-list]");
    const tabs = root.querySelector("[data-tabs]");
    const sections = admin ? {appeals: "积分申诉"} : {
        from: "我发起的", to: "我收到的", swap: "三人换物", credit: "积分流水", reviews: "收到的评价", appeals: "我的申诉"
    };
    function updateTrail(label) {
        if (!admin) window.campusTrail?.setLeaf(label);
    }
    let tab = admin ? "appeals" : root.dataset.swap === "true" ? "swap" : "from";
    let current = 1;
    let generation = 0;

    function card(title, text) {
        const box = node("article", "panel padded");
        box.append(node("h2", "h5", title), node("p", "text-secondary text-break", text));
        list.append(box);
        return box;
    }

    async function change(path, body) {
        await write(path, body);
        await load(tab, current);
    }

    function flags(box, label, rows) {
        box.append(node("p", "small", label + " · " + rows.map(r => r.alias + (r.confirmed ? " 已确认" : " 待确认")).join(" / ")));
    }

    function appointment(box, kind, key, detail, status, partial) {
        const place = document.querySelector("#trade-places").content.firstElementChild.cloneNode(true);
        place.value = detail.tradePlace || "";
        if (detail.appointmentAt) {
            box.append(node("p", "fw-semibold", detail.appointmentAt + " · " + (place.selectedOptions[0]?.text || detail.tradePlace)));
        }
        if (partial) {
            box.append(node("p", "text-warning-emphasis", "已部分交付，不能改约或取消。超时请联系管理员核查。"));
        } else {
            const at = field(box, "校内面交 · 09:00 至 21:00，每半小时一档", "datetime-local",
                detail.appointmentAt?.replace(" ", "T") || "");
            at.step = 1800;
            at.required = true;
            box.append(place);
            button(box, detail.agreedPrice ? "认可金额并确认预约" : "提出或确认预约", () => {
                if (!at.reportValidity() || !place.reportValidity()) return;
                return change(kind + "/appoint", {...key, appointmentAt: at.value.slice(0,16).replace("T"," ") + ":00", tradePlace: place.value});
            }, "primary");
            box.append(node("p", "small", "改约后所有人须重新确认。未预约请在确认后 24 小时内约定，预约后请在约定时间起 24 小时内完成交接。"));
        }
        if (status !== 2) return;
        if (kind === "swap") button(box, "我已到场", () => change("swap/arrive", key));
        button(box, "下载交接二维码", () => api("/api/" + kind + "/qrcode?" + new URLSearchParams(key), {file:true}));
        const token = field(box, "当面扫码后粘贴二维码内容或核销码", "password");
        token.autocomplete = "off";
        window.handoverScanner.mount(box, token, key, node);
        button(box, "已交接，确认核销", async () => {
            let verifyCode;
            try { verifyCode = window.handoverScanner.parse(token.value, key, true); }
            catch (error) { throw new ApiError(error.message); }
            if (confirm("请确认已当面交接物品，核销后不能撤销。")) await change(kind + "/verify", {...key, verifyCode});
        }, "primary");
    }

    function review(box, target) {
        const rating = choice(box, "履约评分", [5,4,3,2,1].map(n => [n, n + " 星"]));
        const comment = field(box, "公开评价（完成后七天内可提交一次）");
        comment.maxLength = 500;
        const tags = field(box, "标签（选填，用逗号隔开）");
        button(box, "提交评价", () => change("review/submit", {...target,rating:Number(rating.value),
            content:comment.value,tags:tags.value.split(/[,，]/).map(s=>s.trim()).filter(Boolean)}));
    }

    async function detail(box, row, incoming) {
        const swap = !!row.groupId;
        const kind = swap ? "swap" : "order";
        const key = swap ? {groupId: row.groupId} : {orderId: row.orderId};
        const d = await api("/api/" + kind + "/detail?" + new URLSearchParams(key));
        const status = d.status ?? d.orderStatus;
        const panel = node("div","border-top pt-3");
        box.querySelector("[data-progress]")?.remove();
        panel.dataset.progress = "";
        box.append(panel);
        const delivered = swap ? d.verificationFlags : d.confirmFlags;
        const partial = status === 2 && delivered.some(r => r.confirmed);
        if (swap) {
            flags(panel, "预约", d.appointmentFlags);
            flags(panel, "到场", d.arrivalFlags);
            flags(panel, "交接", delivered);
            if (!status) button(panel, "确认加入", () => change("swap/confirm", {...key,
                giveItemId:row.giveItem.itemId, receiveItemId:row.receiveItem.itemId}), "primary");
        } else {
            if (d.message) panel.append(node("p", "text-break", "留言 · " + d.message));
            if (d.offerItem) panel.append(node("p", "", "交换物品 · " + d.offerItem.title));
            if (d.agreedPrice) panel.append(node("p", "", "线下结算金额 ¥" + d.agreedPrice));
            flags(panel, status < 2 ? "预约" : "核销", d.confirmFlags);
            if (!status && incoming) {
                const price = d.tradeMode === "consign" ? field(panel,"实际成交金额（元）","text",d.item.price) : null;
                button(panel, "确认申请", () => change("order/confirm", {...key, agreedPrice:price?.value}), "primary");
            }
        }
        if (status === 1 || status === 2) appointment(panel, kind, key, d, status, partial);
        if (status <= 2 && !partial) {
            button(panel, swap ? "撤销整组" : "取消流转", () => {
                const reason = prompt("撤销后释放本次占用。可填写原因，取消则返回。");
                if (reason !== null) return change(kind + "/cancel", {...key, reason});
            }, "outline-danger");
        }
        if (status === 3) review(panel, swap ? {swapGroupId:row.groupId} : key);
        if (d.cancelReason || d.closeReason) panel.append(node("p","text-break",d.cancelReason || d.closeReason));
    }

    function render(row) {
        if (tab === "credit") {
            const box = card(row.reason + " · " + (row.delta > 0 ? "+" : "") + row.delta,
                "#" + row.creditLogId + " · " + row.createdAt + " · 余额 " + row.balanceAfter);
            if (row.bizType !== "appeal") button(box,"申诉",() => {
                const reason = prompt("请说明申诉理由（不超过 500 字）");
                if (reason?.trim()) return change("credit/appeal", {creditLogId:row.creditLogId,reason});
            });
        } else if (tab === "reviews") {
            card(row.reviewerAlias + " · " + row.rating + " 星", [row.createdAt,...row.tags,row.content].filter(Boolean).join(" · "));
        } else if (tab === "appeals") {
            const box = card("流水 #" + row.creditLogId + " · " + ["待复核","已成立","已驳回"][row.status],
                [row.createdAt,row.reason,row.result].filter(Boolean).join(" · "));
            if (admin && !row.status) {
                const result = field(box,"复核意见");
                for (const pass of [true,false]) button(box,pass ? "成立并冲正" : "驳回",() => {
                    if (confirm("确定提交复核结果？")) return change("admin/credit/appeal/audit",{appealId:row.appealId,pass,result:result.value});
                });
            }
        } else {
            const swap = tab === "swap";
            const status = row.status ?? row.orderStatus;
            const title = swap ? "交出 " + (row.giveItem?.title || "已下架") + " → 收到 " + (row.receiveItem?.title || "已下架") : row.itemTitle;
            const state = ["待确认","待预约","待面交","已完成","已取消","违约"][status];
            const text = swap ? "组 #" + row.groupId + " · " + row.confirmedCount + "/3 人确认" :
                "单 #" + row.orderId + " · " + (row.tradeMode === "exchange" ? "交换" : "寄售") + " · " + row.createdAt;
            const box = card(title, state + " · " + text);
            button(box, "查看详情与进度", () => detail(box,row,tab === "to"));
        }
    }

    async function load(next, page) {
        const version = ++generation;
        tab = next;
        current = page;
        updateTrail(sections[tab]);
        tabs.replaceChildren();
        for (const [key,label] of Object.entries(sections)) {
            button(tabs,label,() => load(key,1),tab === key ? "primary" : "outline-primary");
        }
        list.replaceChildren(node("p","","正在加载…"));
        const query = new URLSearchParams({page, pageSize:12});
        const routes = {credit:"credit/log", appeals:"credit/appeal/list", reviews:"review/list", swap:"swap/candidates"};
        if (tab === "swap") query.set("campus",campus);
        if (tab === "reviews") query.set("targetUserId",root.dataset.user);
        if (!routes[tab]) query.set("role",tab);
        try {
            const data = await api("/api/" + (routes[tab] || "order/my") + "?" + query);
            if (version !== generation) return;
            list.replaceChildren();
            if (tab === "swap") {
                const box = card("寻找三人闭环","同校区三件交换物品的期望名称须依次出现在下一件物品标题中。第三人确认后统一占用。");
                button(box,"匹配我的交换物品",() => change("swap/match",{campus}),"primary");
            }
            if (admin) {
                const box = card("面交爽约认定","只处理已关闭、双方确认过预约且无人交付的超时或取消订单。请核查责任和依据后再提交。");
                const order = field(box,"订单 ID","number");
                const party = choice(box,"责任方",[["","选择责任方"],["from","发起方"],["to","物主"]]);
                const evidence = field(box,"依据编号与摘要（不含个人信息，参与人可见）");
                evidence.maxLength = 180;
                button(box,"认定爽约",() => {
                    if (!order.value || !party.value || !evidence.value.trim()) throw new ApiError("请填全认定信息。");
                    if (confirm("确认依据充分并扣除责任方 10 分？")) return change("admin/order/breach",{
                        orderId:Number(order.value),party:party.value,evidence:evidence.value});
                },"outline-danger");
            }
            if (page > Math.max(1, data.pages)) return load(tab, Math.max(1, data.pages));
            const rows = data.list || data;
            if (!rows.length) list.append(node("p", "text-secondary", "暂无记录"));
            rows.forEach(render);
            const nav = node("div");
            if (page > 1) button(nav,"上一页",() => load(tab,page-1));
            if (data.pages) nav.append(node("span", "mx-2", "第 " + page + " / " + data.pages + " 页"));
            if (page < data.pages) button(nav,"下一页",() => load(tab,page+1));
            list.append(nav);
        } catch (error) {
            if (version !== generation) return;
            list.replaceChildren(node("p","","加载失败，请重新选择上方分类。"));
            showError(error);
        }
    }
    load(tab,1);
};
