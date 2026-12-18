(() => {
    "use strict";

    const context = document.querySelector('meta[name="app-context"]').content;
    const csrf = document.querySelector('meta[name="csrf-token"]').content;
    const retryKeys = new Map();
    const allowedFiles = {
        "application/pdf": "pdf",
        "image/png": "png",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet": "xlsx"
    };

    function node(tag, className, content) {
        const element = document.createElement(tag);
        if (className) element.className = className;
        if (content != null) element.textContent = content;
        return element;
    }

    function toast(message, kind = "error", login = false) {
        const box = node("div", "toast app-toast");
        box.dataset.kind = kind;
        const row = node("div", "toast-actions");
        const body = node("div", "toast-body", message);
        if (login) {
            const link = node("a", "d-block mt-1", "前往登录");
            link.href = context + "/pages/login?" + new URLSearchParams({ next: location.pathname.slice(context.length) });
            body.append(link);
        }
        const close = node("button", "btn-close");
        close.type = "button";
        close.setAttribute("aria-label", "关闭提示");
        close.dataset.bsDismiss = "toast";
        row.append(body, close);
        box.append(row);
        document.querySelector("#toast-zone").append(box);
        box.addEventListener("hidden.bs.toast", () => box.remove(), { once: true });
        new bootstrap.Toast(box, { delay: 5500 }).show();
    }

    class ApiError extends Error {
        constructor(message, code) {
            super(message);
            this.code = code;
        }
    }

    function showError(error) {
        if (error.name === "AbortError") return;
        if (error.code === 1002) {
            toast("请登录后继续。", "error", true);
        } else if (error.code === 1003) {
            toast("当前操作未获授权，请检查账号角色和认证状态。");
        } else {
            toast(error instanceof ApiError ? error.message : "请求失败，请稍后重试。");
        }
    }

    function requestKey(operation) {
        if (!retryKeys.has(operation)) {
            const bytes = crypto.getRandomValues(new Uint8Array(16));
            retryKeys.set(operation, Array.from(bytes, byte => byte.toString(16).padStart(2, "0")).join(""));
        }
        return retryKeys.get(operation);
    }

    async function api(path, { method = "GET", body, operation, file = false, signal } = {}) {
        const target = new URL(context + path, location.origin);
        if (target.origin !== location.origin || !target.pathname.startsWith(context + "/api/")) {
            throw new ApiError("请求地址无效。");
        }
        const headers = new Headers({ Accept: file ? Object.keys(allowedFiles).join(", ") + ", application/json" : "application/json" });
        if (method !== "GET" && method !== "HEAD") {
            headers.set("X-CSRF-Token", csrf);
            if (operation) headers.set("Idempotency-Key", requestKey(operation));
        }
        if (body != null && !(body instanceof FormData)) {
            headers.set("Content-Type", "application/json");
            body = JSON.stringify(body);
        }
        const response = await fetch(target, { method, body, headers, signal, credentials: "same-origin", cache: "no-store" });
        const type = response.headers.get("Content-Type")?.split(";")[0].trim().toLowerCase();
        if (type === "application/json" || type?.endsWith("+json")) {
            const result = await response.json();
            if (typeof result.code !== "number") throw new ApiError("服务器响应格式不正确。");
            if (operation && result.code !== 2028) retryKeys.delete(operation);
            if (result.code !== 0) throw new ApiError(result.msg || "请求失败。", result.code);
            if (!file) return result.data;
        }
        if (!file || !response.ok || !Object.hasOwn(allowedFiles, type)) {
            throw new ApiError(file ? "服务器未返回所需的文件。" : "服务器响应格式不正确。");
        }
        const disposition = response.headers.get("Content-Disposition") || "";
        const encoded = /filename\*=UTF-8''([^;]+)/i.exec(disposition);
        const plain = /filename="([^"]+)"/i.exec(disposition);
        let filename = plain?.[1] || "campus-loop." + allowedFiles[type];
        if (encoded) {
            try { filename = decodeURIComponent(encoded[1]); } catch { /* Keep the fallback filename. */ }
        }
        const url = URL.createObjectURL(await response.blob());
        const link = node("a");
        link.href = url;
        link.download = filename.replace(/[\\/]/g, "_");
        document.body.append(link);
        link.click();
        link.remove();
        setTimeout(() => URL.revokeObjectURL(url), 1000);
    }

    function valid(form) {
        form.classList.add("was-validated");
        if (form.checkValidity()) return true;
        form.querySelector(":invalid")?.focus();
        toast("请检查表单中标出的字段。");
        return false;
    }

    async function withButton(button, task) {
        button.disabled = true;
        try { await task(); } catch (error) { showError(error); }
        finally { button.disabled = false; }
    }

    window.initCommunity?.({api, context, node, toast, showError, withButton});
    window.initTrade?.({api, context, node, toast, showError, withButton, ApiError});

    function parameters(form) {
        return new URLSearchParams(Array.from(new FormData(form)).filter(([, value]) => value !== ""));
    }

    function pager(container, page, urlForPage) {
        const nav = container.querySelector("[data-pager]");
        nav.replaceChildren();
        if (!page.pages) return;
        function link(number, label) {
            const anchor = node("a", "btn btn-outline-primary btn-sm", label);
            anchor.href = urlForPage(number);
            anchor.dataset.page = number;
            nav.append(anchor);
        }
        if (page.page > 1) link(Math.min(page.page - 1, page.pages), "上一页");
        nav.append(node("span", "", "第 " + page.page + " / " + page.pages + " 页"));
        if (page.page < page.pages) link(page.page + 1, "下一页");
    }

    function ordinaryClick(event, selector) {
        return event.button === 0 && !event.ctrlKey && !event.shiftKey && !event.metaKey && !event.altKey
            ? event.target.closest(selector) : null;
    }

    // 审核、撤回等操作可能移除末页的最后一条记录，回到最近的非空页。
    function pageLoader(root, endpoint, render, size = 12) {
        const nav = node("nav", "page-controls");
        nav.dataset.pager = "";
        nav.setAttribute("aria-label", "列表分页");
        root.append(nav);
        let current = 1, sequence = 0;
        async function load(page = current) {
            const request = ++sequence;
            root.setAttribute("aria-busy", "true");
            try {
                const read = n => {
                    const path = typeof endpoint === "function" ? endpoint() : endpoint;
                    return api(path + (path.includes("?") ? "&" : "?") + new URLSearchParams({page:n, pageSize:size}));
                };
                let data = await read(page);
                if (request !== sequence) return;
                if (page > Math.max(1, data.pages)) data = await read(Math.max(1, data.pages));
                if (request !== sequence) return;
                current = data.page;
                render(data);
                pager(root, data, n => "#" + n);
            } catch (err) {
                if (request === sequence) {
                    nav.replaceChildren();
                    root.querySelector("tbody")?.replaceChildren();
                    const message = root.querySelector("[data-demand-status], [data-ledger-count], [data-template-total], [data-favorite-count]");
                    if (message) message.textContent = "加载失败，请检查筛选条件后重试。";
                    showError(err);
                }
            } finally {
                if (request === sequence) root.removeAttribute("aria-busy");
            }
        }
        nav.addEventListener("click", event => {
            const link = ordinaryClick(event, "a[data-page]");
            if (!link) return;
            event.preventDefault();
            load(Number(link.dataset.page));
        });
        return load;
    }

    const catalog = document.querySelector("[data-catalog]");
    if (catalog) {
        const form = document.querySelector("#catalog-form");
        const labels = name => new Map(Array.from(form.elements[name].options, option => [option.value, option.textContent]));
        const campusNames = labels("campus");
        const conditionNames = labels("conditionLevel");
        let latest;

        function renderItem(item) {
            const url = context + "/pages/items/" + encodeURIComponent(item.itemId);
            const card = node("article", "item-card panel");
            const photo = node("a", "item-photo");
            photo.href = url;
            photo.tabIndex = -1;
            photo.setAttribute("aria-hidden", "true");
            if (item.cover) {
                const image = node("img");
                image.src = context + "/pages/media/items/" + encodeURIComponent(item.itemId) + "/0";
                image.alt = "";
                image.loading = "lazy";
                photo.append(image);
            } else {
                photo.append(node("span", "photo-placeholder", "暂无图片"));
            }
            const caption = node("div", "item-caption");
            const title = node("h3");
            const link = node("a", "", item.title);
            link.href = url;
            title.append(link);
            const meta = [campusNames.get(item.campus), conditionNames.get(item.conditionLevel)].filter(Boolean).join(" · ");
            const price = item.tradeMode === "consign" ? "¥" + item.price : "以物换物";
            caption.append(title, node("p", "item-meta", meta), node("p", "item-price", price));
            card.append(photo, caption);
            return card;
        }

        async function refresh(query, updateHistory) {
            latest?.abort();
            const pending = new AbortController();
            latest = pending;
            catalog.setAttribute("aria-busy", "true");
            const suffix = "?" + query;
            try {
                const page = await api("/api/item/search" + suffix, { signal: pending.signal });
                if (latest !== pending) return;
                catalog.querySelector("[data-catalog-rows]").replaceChildren(...page.list.map(renderItem));
                catalog.querySelector("[data-catalog-empty]").hidden = page.list.length > 0;
                catalog.querySelector("[data-total]").textContent = page.total + " 件";
                pager(catalog, page, number => {
                    const next = new URLSearchParams(query);
                    next.set("page", number);
                    return form.action + "?" + next;
                });
                if (updateHistory) history.pushState(null, "", form.action + suffix);
            } catch (error) {
                showError(error);
            } finally {
                if (latest === pending) catalog.removeAttribute("aria-busy");
            }
        }

        form.addEventListener("submit", event => {
            event.preventDefault();
            refresh(parameters(form), true);
        });
        document.querySelector("#sort").addEventListener("change", () => form.requestSubmit());
        catalog.addEventListener("click", event => {
            const clear = ordinaryClick(event, "[data-clear-filters]");
            const page = ordinaryClick(event, "a[data-page]");
            if (clear) {
                event.preventDefault();
                for (const control of form.elements) {
                    if (control.name && control.type !== "hidden") control.value = "";
                }
                refresh(new URLSearchParams(), true);
            } else if (page) {
                event.preventDefault();
                refresh(new URL(page.href).searchParams, true);
            }
        });
        addEventListener("popstate", () => {
            const query = new URLSearchParams(location.search);
            for (const control of form.elements) {
                if (control.name) control.value = query.get(control.name) || (control.name === "pageSize" ? "12" : "");
            }
            refresh(query, false);
        });
    }

    const login = document.querySelector("#login-form");
    login?.addEventListener("submit", event => {
        event.preventDefault();
        if (!valid(login)) return;
        withButton(login.querySelector('button[type="submit"]'), async () => {
            const result = await api("/api/login", { method: "POST", body: Object.fromEntries(new FormData(login)) });
            const next = login.dataset.next;
            const personal = next && next !== "/pages/dashboard" && next !== "/pages/ledger";
            const allowed = next === result.redirect || (personal && result.role === "student");
            location.assign(context + (allowed ? next : result.redirect));
        });
    });

    const register = document.querySelector("#register-form");
    const sendCode = register?.querySelector("[data-send-code]");
    sendCode?.addEventListener("click", () => {
        const email = register.elements.email;
        if (!email.reportValidity()) return;
        withButton(sendCode, async () => {
            await api("/api/auth/code", { method: "POST", body: { email: email.value } });
            toast("验证码已发送，请查收校园邮箱。", "success");
        });
    });
    register?.addEventListener("submit", event => {
        event.preventDefault();
        if (!valid(register)) return;
        withButton(register.querySelector('button[type="submit"]'), async () => {
            await api("/api/auth/register", { method: "POST", body: Object.fromEntries(new FormData(register)) });
            register.reset();
            register.closest("details").open = false;
            login.elements.username.focus();
            toast("注册成功，校园邮箱已通过核对。请登录。", "success");
        });
    });

    const verify = document.querySelector("#verify-form");
    verify?.addEventListener("submit", event => {
        event.preventDefault();
        if (!valid(verify)) return;
        withButton(verify.querySelector('button[type="submit"]'), async () => {
            await api("/api/auth/verify", { method: "POST", operation: "auth-verify", body: Object.fromEntries(new FormData(verify)) });
            verify.reset();
            verify.closest("[data-verify-panel]").hidden = true;
            document.querySelector("[data-verify-status]").textContent = "待人工复核";
        });
    });

    const profileForm = document.querySelector("#profile-form");
    profileForm?.addEventListener("submit", event => {
        event.preventDefault();
        if (!valid(profileForm)) return;
        const campus = profileForm.elements.campus;
        withButton(profileForm.querySelector('button[type="submit"]'), async () => {
            const saved = await api("/api/user/profile/update", { method: "POST", operation: "profile-update",
                body: Object.fromEntries(new FormData(profileForm)) });
            // 以服务端保存结果回填，避免本地清空与实际持久化不一致。
            const campusLabels = new Map(Array.from(campus.options, option => [option.value, option.textContent.trim()]));
            profileForm.elements.campus.value = saved.campus || "";
            profileForm.elements.phone.value = saved.phone || "";
            document.querySelector("[data-profile-campus]").textContent =
                campusLabels.get(saved.campus || "") || "未设置";
            document.querySelector("[data-profile-phone]").textContent = saved.phone || "未填写";
            profileForm.closest("[data-profile-edit]").open = false;
            toast("资料已更新。", "success");
        });
    });

    const avatarForm = document.querySelector("#avatar-form");
    avatarForm?.addEventListener("submit", event => {
        event.preventDefault();
        if (!valid(avatarForm)) return;
        const file = avatarForm.elements.file.files[0];
        if (!file || !["image/jpeg", "image/png", "image/webp"].includes(file.type) || file.size > 2 * 1024 * 1024) {
            toast("头像仅支持不超过 2 MB 的 JPG、PNG 或 WebP 图片。");
            avatarForm.elements.file.focus();
            return;
        }
        withButton(avatarForm.querySelector('button[type="submit"]'), async () => {
            const body = new FormData();
            body.append("file", file);
            const saved = await api("/api/user/avatar", { method: "POST", body });
            const picture = document.querySelector("[data-profile-avatar]");
            const empty = document.querySelector("[data-profile-avatar-empty]");
            picture.src = context + "/pages/media/avatars/" + encodeURIComponent(saved.userId) + "?v=" + Date.now();
            picture.hidden = false;
            if (empty) empty.hidden = true;
            avatarForm.reset();
            toast("头像已更新。", "success");
        });
    });

    const passwordForm = document.querySelector("#password-form");
    passwordForm?.addEventListener("submit", event => {
        event.preventDefault();
        const confirmField = passwordForm.elements.confirmPassword;
        const mismatch = confirmField.value !== passwordForm.elements.newPassword.value;
        confirmField.setCustomValidity(mismatch ? "两次输入的新密码不一致。" : "");
        if (!valid(passwordForm)) return;
        withButton(passwordForm.querySelector('button[type="submit"]'), async () => {
            await api("/api/user/password", { method: "POST", body: {
                oldPassword: passwordForm.elements.oldPassword.value,
                newPassword: passwordForm.elements.newPassword.value
            } });
            passwordForm.reset();
            toast("密码已更新，正在重新加载页面。", "success");
            // 改密后服务端会轮换会话凭证，旧 CSRF 令牌立即失效，必须刷新拿到新令牌。
            setTimeout(() => location.reload(), 900);
        });
    });

    const logout = document.querySelector("[data-logout]");
    logout?.addEventListener("click", () => withButton(logout, async () => {
        await api("/api/logout", { method: "POST" });
        location.assign(context + "/");
    }));

    const favoriteButton = document.querySelector("[data-favorite-item]");
    favoriteButton?.addEventListener("click", () => {
        const itemId = Number(favoriteButton.dataset.favoriteItem);
        const favorite = favoriteButton.dataset.favorited !== "true";
        withButton(favoriteButton, async () => {
            const result = await api("/api/item/favorite", { method: "POST", operation: "favorite:" + itemId,
                body: { itemId, favorite } });
            favoriteButton.dataset.favorited = String(result.favorite);
            favoriteButton.setAttribute("aria-pressed", String(result.favorite));
            favoriteButton.classList.toggle("btn-primary", result.favorite);
            favoriteButton.classList.toggle("btn-outline-primary", !result.favorite);
            favoriteButton.textContent = result.favorite ? "取消收藏" : "收藏";
            toast(result.favorite ? "已收藏。" : "已取消收藏。", "success");
        });
    });

    const reportEntry = document.querySelector("[data-report-entry]");
    if (reportEntry) {
        const reportForm = reportEntry.querySelector("[data-report-entry-form]");
        const reportToggle = reportEntry.querySelector("[data-report-toggle]");
        reportToggle.addEventListener("click", () => {
            reportForm.hidden = !reportForm.hidden;
            reportToggle.setAttribute("aria-expanded", String(!reportForm.hidden));
            if (!reportForm.hidden) reportForm.elements.reason.focus();
        });
        reportEntry.querySelector("[data-report-cancel]").addEventListener("click", () => {
            reportForm.reset();
            reportForm.classList.remove("was-validated");
            reportForm.hidden = true;
            reportToggle.setAttribute("aria-expanded", "false");
        });
        reportForm.addEventListener("submit", event => {
            event.preventDefault();
            if (!valid(reportForm)) return;
            const targetId = Number(reportForm.dataset.targetId);
            withButton(reportForm.querySelector('button[type="submit"]'), async () => {
                await api("/api/report/submit", { method: "POST", operation: "report:item:" + targetId,
                    body: { targetType: "item", targetId, reason: reportForm.elements.reason.value } });
                reportForm.reset();
                reportForm.classList.remove("was-validated");
                reportForm.hidden = true;
                reportToggle.setAttribute("aria-expanded", "false");
                toast("举报已提交，管理员会尽快核查。", "success");
            });
        });
    }

    const accountRoot = document.querySelector("[data-account-root]");
    if (accountRoot) {
        const reasonPanel = document.querySelector("[data-account-reason]");
        const reasonTitle = reasonPanel.querySelector("[data-account-reason-title]");
        const reasonScope = reasonPanel.querySelector("[data-account-scope]");
        const remark = reasonPanel.elements.remark;
        let pendingAccount = null;

        function openReason(mode, userId, label) {
            pendingAccount = { mode, userId };
            reasonTitle.textContent = mode === "verifyReject" ? "填写驳回原因"
                : mode === "disable" ? "填写停用原因" : "填写启用原因";
            reasonScope.textContent = "对象：" + label + "（ID " + userId + "）";
            // 启用用一句默认说明，省得管理员每次手打；驳回与停用必须自己写清依据。
            remark.value = mode === "enable" ? "复核后恢复" : "";
            reasonPanel.classList.remove("was-validated");
            reasonPanel.hidden = false;
            remark.focus();
        }

        function closeReason() {
            pendingAccount = null;
            remark.value = "";
            reasonPanel.classList.remove("was-validated");
            reasonPanel.hidden = true;
        }

        accountRoot.addEventListener("click", event => {
            const pass = event.target.closest("[data-account-pass]");
            if (pass) {
                const userId = Number(pass.dataset.accountPass);
                withButton(pass, async () => {
                    await api("/api/admin/user/verify", { method: "POST", body: { userId, pass: true, remark: null } });
                    toast("认证已通过。", "success");
                    setTimeout(() => location.reload(), 700);
                });
                return;
            }
            const reject = event.target.closest("[data-account-verify-reject]");
            if (reject) {
                openReason("verifyReject", Number(reject.dataset.accountVerifyReject), reject.dataset.accountLabel);
                return;
            }
            const toggle = event.target.closest("[data-account-status]");
            if (toggle) {
                const next = Number(toggle.dataset.accountStatus);
                openReason(next === 0 ? "disable" : "enable", Number(toggle.dataset.accountUser), toggle.dataset.accountLabel);
            }
        });

        reasonPanel.querySelector("[data-account-cancel]").addEventListener("click", closeReason);

        reasonPanel.addEventListener("submit", event => {
            event.preventDefault();
            if (!pendingAccount || !valid(reasonPanel)) return;
            const { mode, userId } = pendingAccount;
            const text = remark.value.trim();
            withButton(reasonPanel.querySelector('button[type="submit"]'), async () => {
                if (mode === "verifyReject") {
                    await api("/api/admin/user/verify", { method: "POST", body: { userId, pass: false, remark: text } });
                } else {
                    await api("/api/admin/user/status", { method: "POST",
                        body: { userId, status: mode === "disable" ? 0 : 1, reason: text } });
                }
                toast(mode === "verifyReject" ? "已驳回认证。" : mode === "disable" ? "账号已停用。" : "账号已启用。", "success");
                closeReason();
                setTimeout(() => location.reload(), 700);
            });
        });
    }

    const audit = document.querySelector("[data-audit-root]");
    if (audit) {
        const rows = audit.querySelector("[data-audit-rows]");
        const table = audit.querySelector("[data-audit-table]");
        const empty = audit.querySelector("[data-audit-empty]");
        const total = audit.querySelector("[data-audit-total]");
        const all = audit.querySelector("[data-audit-all]");
        const selectedLabel = audit.querySelector("[data-audit-selected]");
        const passButton = audit.querySelector('[data-audit-batch="pass"]');
        const rejectButton = audit.querySelector('[data-audit-batch="reject"]');
        const reasonPanel = document.querySelector("[data-audit-reason]");
        const reasonScope = reasonPanel.querySelector("[data-audit-scope]");
        const remark = reasonPanel.querySelector("#audit-remark");
        const summary = document.querySelector("[data-audit-summary]");
        const summaryText = summary.querySelector("[data-audit-summary-text]");
        const summaryList = summary.querySelector("[data-audit-summary-list]");
        const marks = new Map();
        let pendingReject = null;

        const checks = () => Array.from(rows.querySelectorAll("[data-audit-check]"));
        const selectedIds = () => checks().filter(box => box.checked).map(box => Number(box.value));

        function syncSelection() {
            const boxes = checks();
            const chosen = boxes.filter(box => box.checked).length;
            selectedLabel.textContent = "已选 " + chosen + " 项";
            passButton.disabled = chosen === 0;
            rejectButton.disabled = chosen === 0;
            all.checked = chosen > 0 && chosen === boxes.length;
            all.indeterminate = chosen > 0 && chosen < boxes.length;
        }

        function auditRow(row) {
            const tr = node("tr");
            tr.dataset.auditRow = row.itemId;
            const checkCell = node("td", "audit-check");
            const box = node("input", "form-check-input");
            box.type = "checkbox";
            box.dataset.auditCheck = "";
            box.value = row.itemId;
            box.setAttribute("aria-label", "选择 " + row.title);
            checkCell.append(box);
            const titleCell = node("td");
            const link = node("a", "", row.title);
            link.href = context + "/pages/items/" + encodeURIComponent(row.itemId);
            const mark = node("small", "audit-result");
            mark.dataset.auditResult = "";
            const seen = marks.get(row.itemId);
            if (seen) {
                mark.textContent = seen.text;
                mark.classList.add(seen.ok ? "text-success" : "text-danger");
            }
            titleCell.append(link, mark);
            const actions = node("td", "row-actions");
            for (const [kind, label, className] of [["pass", "通过", "btn btn-link btn-sm"],
                ["reject", "驳回", "btn btn-link btn-sm text-danger"]]) {
                const button = node("button", className, label);
                button.type = "button";
                button.dataset.auditOne = kind;
                actions.append(button);
            }
            tr.append(checkCell, titleCell, node("td", "", row.ownerAlias || "未知"),
                node("td", "", String(row.createdAt || "").replace("T", " ")), actions);
            return tr;
        }

        function renderPage(page) {
            rows.replaceChildren(...page.list.map(auditRow));
            table.hidden = page.list.length === 0;
            empty.hidden = page.list.length > 0;
            total.textContent = page.total + " 条待审";
            pager(audit, page, target => context + "/pages/admin/audit?page=" + target);
            syncSelection();
        }

        function rowTitle(itemId) {
            const link = rows.querySelector('[data-audit-row="' + itemId + '"] td a');
            return link ? link.textContent : "#" + itemId;
        }

        function showResults(data) {
            const passed = data.filter(item => item.code === 0).length;
            summary.hidden = false;
            summaryText.textContent = "本次提交 " + data.length + " 条：" + passed + " 条成功 · "
                + (data.length - passed) + " 条失败";
            summaryList.replaceChildren(...data.map(item => {
                const ok = item.code === 0;
                const title = rowTitle(item.id);
                marks.set(item.id, { ok, text: ok ? item.msg : "失败：" + item.msg });
                const line = node("li", ok ? "is-ok" : "is-bad", title + " · " + (ok ? item.msg : "失败：" + item.msg));
                return line;
            }));
        }

        async function submit(ids, pass, text) {
            const auditResult = await api("/api/admin/item/audit", { method: "POST", operation: "item-audit",
                body: { ids, pass, remark: text || null } });
            showResults(auditResult);
            const query = new URLSearchParams(location.search);
            let data = await api("/api/admin/item/pending?" + query);
            if (data.page > Math.max(data.pages, 1)) {
                query.set("page", Math.max(data.pages, 1));
                data = await api("/api/admin/item/pending?" + query);
                history.replaceState(null, "", context + "/pages/admin/audit?" + query);
            }
            renderPage(data);
        }

        function closeReason() {
            pendingReject = null;
            reasonPanel.hidden = true;
            remark.value = "";
        }

        function openReason(ids) {
            if (!ids.length) return;
            pendingReject = ids;
            reasonScope.textContent = ids.length === 1
                ? "将对 1 条物品执行驳回，原因会随通知发给发布者。"
                : "将对 " + ids.length + " 条物品执行驳回，同一条原因会发给各自的发布者。";
            reasonPanel.hidden = false;
            reasonPanel.scrollIntoView({ block: "center" });
            remark.focus();
        }

        all.addEventListener("change", () => {
            for (const box of checks()) box.checked = all.checked;
            syncSelection();
        });

        rows.addEventListener("change", event => {
            if (event.target.matches("[data-audit-check]")) syncSelection();
        });

        audit.addEventListener("click", event => {
            const single = event.target.closest("[data-audit-one]");
            if (single) {
                const id = Number(single.closest("[data-audit-row]").dataset.auditRow);
                if (single.dataset.auditOne === "pass") {
                    withButton(single, () => submit([id], true, null));
                } else {
                    openReason([id]);
                }
                return;
            }
            const batch = event.target.closest("[data-audit-batch]");
            if (batch) {
                const ids = selectedIds();
                if (!ids.length) return;
                if (batch.dataset.auditBatch === "pass") {
                    if (!confirm("确定为选中的 " + ids.length + " 条物品执行通过？")) return;
                    withButton(batch, () => submit(ids, true, null)).then(syncSelection);
                } else {
                    openReason(ids);
                }
                return;
            }
            const link = ordinaryClick(event, "a[data-page]");
            if (!link) return;
            event.preventDefault();
            const query = new URL(link.href).searchParams;
            audit.setAttribute("aria-busy", "true");
            api("/api/admin/item/pending?" + query)
                .then(page => {
                    renderPage(page);
                    history.replaceState(null, "", context + "/pages/admin/audit?" + query);
                })
                .catch(showError)
                .finally(() => audit.removeAttribute("aria-busy"));
        });

        reasonPanel.addEventListener("submit", event => {
            event.preventDefault();
            if (!pendingReject) return;
            const text = remark.value.trim();
            if (!text) {
                toast("驳回必须填写原因。");
                remark.focus();
                return;
            }
            const ids = pendingReject;
            withButton(reasonPanel.querySelector('button[type="submit"]'), async () => {
                await submit(ids, false, text);
                closeReason();
            });
        });

        reasonPanel.querySelector("[data-audit-cancel]").addEventListener("click", closeReason);
        syncSelection();
    }

    const demandAudit = document.querySelector("[data-demand-audit-root]");
    if (demandAudit) {
        const campusNames = new Map(Array.from(demandAudit.querySelector("[data-campus-labels]").content.children,
            entry => [entry.dataset.code, entry.textContent]));
        const tbody = demandAudit.querySelector("[data-demand-rows]");
        const table = demandAudit.querySelector("[data-demand-table]");
        const status = demandAudit.querySelector("[data-demand-status]");
        const total = demandAudit.querySelector("[data-demand-total]");
        const reasonPanel = demandAudit.querySelector("[data-demand-reason]");
        const reasonField = demandAudit.querySelector("#demand-remark");
        let pendingReject = null;

        function demandBudget(row) {
            if (row.budgetMin == null && row.budgetMax == null) return "—";
            return (row.budgetMin == null ? "不限" : row.budgetMin) + "–" + (row.budgetMax == null ? "不限" : row.budgetMax);
        }

        function demandRow(row) {
            const tr = node("tr");
            tr.dataset.demandRow = row.demandId;
            tr.append(node("td", "", row.title || "#" + row.demandId),
                node("td", "", row.requesterAlias || "未知"),
                node("td", "", row.demandType === 0 ? "课程求物" : "自定义需求"),
                node("td", "", campusNames.get(row.campus) || row.campus || "—"),
                node("td", "", row.specKey || "—"),
                node("td", "", demandBudget(row)),
                node("td", "", String(row.deadline || "").replace("T", " ")));
            const actions = node("td", "row-actions");
            const pass = node("button", "btn btn-link btn-sm", "通过");
            pass.type = "button";
            pass.dataset.demandPass = row.demandId;
            const reject = node("button", "btn btn-link btn-sm text-danger", "驳回");
            reject.type = "button";
            reject.dataset.demandReject = row.demandId;
            actions.append(pass, reject);
            tr.append(actions);
            return tr;
        }

        function closeDemandReason() {
            pendingReject = null;
            reasonPanel.hidden = true;
            reasonField.value = "";
        }

        const loadDemand = pageLoader(demandAudit, "/api/admin/demand/pending", page => {
            closeDemandReason();
            tbody.replaceChildren(...page.list.map(demandRow));
            table.hidden = page.list.length === 0;
            total.textContent = page.total + " 条待审";
            status.textContent = page.list.length ? "" : "当前没有待审求物。";
        }, 20);

        async function auditDemand(demandId, pass, remark) {
            const body = { demandId: Number(demandId), pass };
            if (remark) body.remark = remark;
            await api("/api/admin/demand/audit", { method: "POST", body, operation: "demand-audit" });
            toast(pass ? "求物已通过审核。" : "求物已驳回。", "success");
            closeDemandReason();
            await loadDemand();
        }

        demandAudit.addEventListener("click", event => {
            const pass = event.target.closest("[data-demand-pass]");
            if (pass) {
                withButton(pass, () => auditDemand(pass.dataset.demandPass, true, null));
                return;
            }
            const reject = event.target.closest("[data-demand-reject]");
            if (reject) {
                pendingReject = reject.dataset.demandReject;
                reasonPanel.hidden = false;
                reasonField.value = "";
                reasonField.focus();
                return;
            }
            if (event.target.closest("[data-demand-cancel]")) closeDemandReason();
        });

        reasonPanel.addEventListener("submit", event => {
            event.preventDefault();
            if (!pendingReject) return;
            const remark = reasonField.value.trim();
            if (!remark) {
                toast("驳回求物必须填写原因。");
                reasonField.focus();
                return;
            }
            withButton(reasonPanel.querySelector('button[type="submit"]'), () => auditDemand(pendingReject, false, remark));
        });

        loadDemand();
    }

    const marketRoot = document.querySelector("[data-market-root]");
    if (marketRoot) {
        const form = marketRoot.querySelector("[data-market-form]");
        form.addEventListener("submit", event => {
            event.preventDefault();
            if (!valid(form)) return;
            const orderId = Number(form.elements.orderId.value);
            const reason = form.elements.reason.value.trim();
            withButton(form.querySelector('button[type="submit"]'), async () => {
                const saved = await api("/api/admin/market/exclude", { method: "POST",
                    body: { orderId, reason }, operation: "market-exclude" });
                toast("已排除成交单 #" + orderId + "，重算后样本 " + saved.sampleSize + " 笔。", "success");
                form.reset();
            });
        });
    }

    const dictionary = document.querySelector("[data-dict-root]");
    if (dictionary) {
        const form = document.querySelector("[data-dict-form]");
        let type = dictionary.dataset.dictType;
        let editing = null;

        function syncTabs() {
            for (const link of dictionary.querySelectorAll("[data-dict-link]")) {
                const active = link.dataset.dictLink === type;
                link.classList.toggle("btn-primary", active);
                link.classList.toggle("btn-outline-secondary", !active);
                if (active) link.setAttribute("aria-current", "true");
                else link.removeAttribute("aria-current");
            }
        }

        function renderRows(list) {
            const tbody = dictionary.querySelector("[data-dict-rows]");
            tbody.replaceChildren(...list.map(row => {
                const tr = node("tr");
                tr.dataset.dictRow = row.dictCode;
                tr.dataset.label = row.label;
                tr.dataset.value = row.valueJson == null ? "" : JSON.stringify(row.valueJson);
                tr.dataset.sort = row.sortNo == null ? 0 : row.sortNo;
                tr.dataset.status = row.status == null ? 0 : row.status;
                const code = node("td");
                code.append(node("code", "", row.dictCode));
                const value = node("td", "dict-value", row.valueJson == null ? "—" : JSON.stringify(row.valueJson));
                const status = node("td");
                status.append(node("span", row.status === 1 ? "dict-status" : "dict-status is-off",
                    row.status === 1 ? "启用" : "停用"));
                const actions = node("td", "row-actions");
                const edit = node("button", "btn btn-link btn-sm", "编辑");
                edit.type = "button";
                edit.dataset.dictEdit = "";
                const toggle = node("button", "btn btn-link btn-sm", row.status === 1 ? "停用" : "启用");
                toggle.type = "button";
                toggle.dataset.dictToggle = "";
                const remove = node("button", "btn btn-link btn-sm text-danger", "删除");
                remove.type = "button";
                remove.dataset.dictDelete = "";
                actions.append(edit, toggle, remove);
                tr.append(code, node("td", "", row.label), value,
                    node("td", "", String(row.sortNo == null ? 0 : row.sortNo)), status, actions);
                return tr;
            }));
            const empty = list.length === 0;
            dictionary.querySelector("[data-dict-table]").hidden = empty;
            dictionary.querySelector("[data-dict-empty]").hidden = !empty;
            dictionary.querySelector("[data-dict-total]").textContent = list.length + " 项";
        }

        async function load(next) {
            dictionary.setAttribute("aria-busy", "true");
            try {
                const list = await api("/api/admin/dict/" + encodeURIComponent(next));
                type = next;
                form.hidden = true;
                syncTabs();
                renderRows(list);
                history.replaceState(null, "", context + "/pages/admin/config?type=" + encodeURIComponent(next));
            } catch (error) {
                showError(error);
            } finally {
                dictionary.removeAttribute("aria-busy");
            }
        }

        function openForm(row) {
            editing = row ? row.dictCode : null;
            form.hidden = false;
            form.classList.remove("was-validated");
            form.elements.dictCode.value = row ? row.dictCode : "";
            form.elements.dictCode.readOnly = Boolean(row);
            form.elements.label.value = row ? row.label : "";
            form.elements.sortNo.value = row ? row.sortNo : 0;
            form.elements.valueJson.value = row ? row.valueText : "";
            form.querySelector("[data-dict-form-title]").textContent = row ? "编辑条目" : "新增条目";
            form.querySelector("[data-dict-form-hint]").textContent = row
                ? "编码不可修改；附加值留空表示不修改已有内容。"
                : "编码用于业务数据引用，创建后不可修改。";
            form.scrollIntoView({ block: "center" });
            (row ? form.elements.label : form.elements.dictCode).focus();
        }

        function act(button, task) {
            return withButton(button, async () => {
                try {
                    await task();
                } catch (error) {
                    showError(error);
                }
            });
        }

        dictionary.addEventListener("click", event => {
            const link = ordinaryClick(event, "a[data-dict-link]");
            if (link) {
                event.preventDefault();
                load(link.dataset.dictLink);
                return;
            }
            const trigger = event.target.closest("[data-dict-edit], [data-dict-toggle], [data-dict-delete]");
            if (!trigger) return;
            const row = trigger.closest("[data-dict-row]");
            if (!row) return;
            if (trigger.hasAttribute("data-dict-edit")) {
                openForm({
                    dictCode: row.dataset.dictRow,
                    label: row.dataset.label,
                    valueText: row.dataset.value,
                    sortNo: row.dataset.sort
                });
                return;
            }
            if (trigger.hasAttribute("data-dict-toggle")) {
                const status = Number(row.dataset.status) === 1 ? 0 : 1;
                act(trigger, async () => {
                    await api("/api/admin/dict/" + encodeURIComponent(type), {
                        method: "PUT",
                        body: { dictCode: row.dataset.dictRow, status },
                        operation: "dict-status"
                    });
                    await load(type);
                    toast(status === 1 ? "已启用该条目。" : "已停用该条目。", "ok");
                });
                return;
            }
            if (!confirm("删除后该编码不可再次使用，确定删除「" + row.dataset.label + "」？")) return;
            act(trigger, async () => {
                await api("/api/admin/dict/" + encodeURIComponent(type), {
                    method: "DELETE",
                    body: { dictCode: row.dataset.dictRow },
                    operation: "dict-delete"
                });
                await load(type);
                toast("已删除该条目。", "ok");
            });
        });

        dictionary.querySelector("[data-dict-new]").addEventListener("click", () => openForm(null));
        form.querySelector("[data-dict-cancel]").addEventListener("click", () => {
            form.hidden = true;
            form.classList.remove("was-validated");
        });

        form.addEventListener("submit", event => {
            event.preventDefault();
            if (!valid(form)) return;
            const raw = form.elements.valueJson.value.trim();
            let valueJson = null;
            if (raw) {
                try {
                    valueJson = JSON.parse(raw);
                } catch {
                    toast("附加值必须是合法 JSON，或留空。");
                    form.elements.valueJson.focus();
                    return;
                }
            }
            const editingRow = Boolean(editing);
            const body = {
                dictCode: editingRow ? editing : form.elements.dictCode.value.trim(),
                label: form.elements.label.value.trim(),
                valueJson,
                sortNo: Number(form.elements.sortNo.value || 0)
            };
            act(form.querySelector('button[type="submit"]'), async () => {
                await api("/api/admin/dict/" + encodeURIComponent(type), {
                    method: editingRow ? "PUT" : "POST",
                    body,
                    operation: "dict-save"
                });
                form.hidden = true;
                await load(type);
                toast(editingRow ? "已保存修改。" : "已新增条目。", "ok");
            });
        });

        syncTabs();
    }

    // 字典、课程与社团为全量小目录。筛选及翻页只隐藏行，不丢弃原有的编辑事件。
    for (const body of document.querySelectorAll("[data-dict-rows], [data-course-rows], [data-club-rows]")) {
        const table = body.closest(".table-responsive");
        const search = node("input", "form-control my-2");
        search.type = "search";
        search.placeholder = "筛选当前目录";
        search.setAttribute("aria-label", "按名称或内容筛选当前目录");
        const nav = node("nav", "page-controls");
        nav.setAttribute("aria-label", "目录分页");
        table.before(search);
        table.after(nav);
        function display(number = 1) {
            const query = search.value.trim().toLowerCase();
            const rows = Array.from(body.rows);
            const matches = rows.filter(row => row.textContent.toLowerCase().includes(query));
            const pages = Math.ceil(matches.length / 12);
            const page = Math.min(number, Math.max(pages, 1));
            rows.forEach(row => row.hidden = true);
            matches.slice((page-1)*12, page*12).forEach(row => row.hidden = false);
            nav.replaceChildren();
            const move = (label, n) => {
                const b = node("button", "btn btn-outline-primary btn-sm", label);
                b.type = "button";
                b.onclick = () => display(n);
                nav.append(b);
            };
            if (page > 1) move("上一页", page-1);
            nav.append(node("span", "", pages ? "第 " + page + " / " + pages + " 页" : "暂无匹配项"));
            if (page < pages) move("下一页", page+1);
        }
        search.addEventListener("input", () => display());
        new MutationObserver(() => display()).observe(body, {childList:true});
        display();
    }

    const templateAdmin = document.querySelector("[data-template-admin]");
    if (templateAdmin) {
        const form = document.querySelector("[data-template-form]");
        const rowsBody = templateAdmin.querySelector("[data-template-rows]");
        const categoryNames = new Map(Array.from(form.elements.categoryId.options,
            option => [option.value, option.textContent]));
        const courseNames = new Map(Array.from(form.elements.courseId.options,
            option => [option.value, option.textContent]));
        let editing = null;

        function templateRow(row) {
            const tr = node("tr");
            tr.dataset.templateRow = row.templateId;
            tr.dataset.name = row.name || "";
            tr.dataset.title = row.title || "";
            tr.dataset.category = row.categoryId == null ? "" : row.categoryId;
            tr.dataset.course = row.courseId == null ? "" : row.courseId;
            tr.dataset.spec = row.specKey || "";
            tr.dataset.hint = row.accessoryHint || "";
            const actions = node("td", "row-actions");
            const edit = node("button", "btn btn-link btn-sm", "编辑");
            edit.type = "button";
            edit.dataset.templateEdit = "";
            actions.append(edit);
            tr.append(node("td", "", row.name), node("td", "", row.title),
                node("td", "", categoryNames.get(String(row.categoryId)) || "—"),
                node("td", "", row.courseId == null ? "不绑定" : (courseNames.get(String(row.courseId)) || "—")),
                node("td", "", row.specKey), node("td", "", String(row.checkedAt || "—")), actions);
            return tr;
        }

        const loadTemplates = pageLoader(templateAdmin, "/api/template/list", page => {
            const rows = page.list.map(templateRow);
            rowsBody.replaceChildren(...rows);
            templateAdmin.querySelector("[data-template-table]").hidden = !rows.length;
            templateAdmin.querySelector("[data-template-empty]").hidden = rows.length > 0;
            templateAdmin.querySelector("[data-template-total]").textContent = page.total + " 项";
        });

        loadTemplates();

        function openTemplateForm(row) {
            editing = row ? row.templateId : null;
            form.hidden = false;
            form.classList.remove("was-validated");
            form.elements.name.value = row ? row.name : "";
            form.elements.title.value = row ? row.title : "";
            form.elements.specKey.value = row ? row.specKey : "";
            form.elements.categoryId.value = row && row.categoryId != null ? String(row.categoryId) : "";
            form.elements.courseId.value = row && row.courseId != null ? String(row.courseId) : "";
            form.elements.accessoryHint.value = row && row.accessoryHint ? row.accessoryHint : "";
            form.querySelector("[data-template-form-title]").textContent = row ? "编辑模板" : "新增模板";
            form.scrollIntoView({ block: "center" });
            (row ? form.elements.name : form.elements.categoryId).focus();
        }

        templateAdmin.addEventListener("click", event => {
            const edit = event.target.closest("[data-template-edit]");
            if (!edit) return;
            const row = edit.closest("[data-template-row]");
            if (!row) return;
            openTemplateForm({
                templateId: Number(row.dataset.templateRow),
                name: row.dataset.name,
                title: row.dataset.title,
                categoryId: row.dataset.category,
                courseId: row.dataset.course ? Number(row.dataset.course) : null,
                specKey: row.dataset.spec,
                accessoryHint: row.dataset.hint || null
            });
        });

        templateAdmin.querySelector("[data-template-new]").addEventListener("click", () => openTemplateForm(null));
        form.querySelector("[data-template-cancel]").addEventListener("click", () => {
            form.hidden = true;
            form.classList.remove("was-validated");
        });

        form.addEventListener("submit", event => {
            event.preventDefault();
            if (!valid(form)) return;
            const course = form.elements.courseId.value;
            const creating = editing == null;
            const body = {
                templateId: editing,
                name: form.elements.name.value.trim(),
                title: form.elements.title.value.trim(),
                specKey: form.elements.specKey.value.trim(),
                categoryId: Number(form.elements.categoryId.value),
                courseId: course ? Number(course) : null,
                accessoryHint: form.elements.accessoryHint.value.trim() || null,
                status: null
            };
            withButton(form.querySelector('button[type="submit"]'), async () => {
                try {
                    await api("/api/admin/template/save", { method: "POST", body, operation: "template-save" });
                    form.hidden = true;
                    await loadTemplates();
                    toast(creating ? "已新增模板。" : "已保存模板修改。", "success");
                } catch (error) {
                    showError(error);
                }
            });
        });
    }

    const courseAdmin = document.querySelector("[data-course-admin]");
    if (courseAdmin) {
        const form = document.querySelector("[data-course-form]");
        let editing = null;

        function openCourseForm(row) {
            editing = row ? Number(row.dataset.courseRow) : null;
            form.hidden = false;
            form.classList.remove("was-validated");
            form.elements.courseCode.value = row ? row.dataset.code : "";
            form.elements.name.value = row ? row.dataset.name : "";
            form.elements.major.value = row ? row.dataset.major || "" : "";
            form.elements.campus.value = row ? row.dataset.campus : form.elements.campus.options[0].value;
            form.elements.specHint.value = row ? row.dataset.hint || "" : "";
            form.querySelector("[data-course-form-title]").textContent = row ? "编辑课程" : "新增课程";
            form.scrollIntoView({ block: "center" });
            form.elements.courseCode.focus();
        }

        courseAdmin.addEventListener("click", event => {
            const edit = event.target.closest("[data-course-edit]");
            if (edit) openCourseForm(edit.closest("[data-course-row]"));
        });
        courseAdmin.querySelector("[data-course-new]").addEventListener("click", () => openCourseForm(null));
        form.querySelector("[data-course-cancel]").addEventListener("click", () => {
            form.hidden = true;
            form.classList.remove("was-validated");
        });

        form.addEventListener("submit", event => {
            event.preventDefault();
            if (!valid(form)) return;
            const creating = editing == null;
            const body = {
                courseId: editing,
                courseCode: form.elements.courseCode.value.trim(),
                name: form.elements.name.value.trim(),
                major: form.elements.major.value.trim() || null,
                campus: form.elements.campus.value,
                specHint: form.elements.specHint.value.trim() || null
            };
            withButton(form.querySelector('button[type="submit"]'), async () => {
                await api("/api/admin/course/save", { method: "POST", body });
                toast(creating ? "已新增课程。" : "已保存课程修改。", "success");
                setTimeout(() => location.reload(), 700);
            });
        });
    }

    const clubAdmin = document.querySelector("[data-club-admin]");
    if (clubAdmin) {
        const form = document.querySelector("[data-club-form]");
        let editing = null;

        function openClubForm(row) {
            editing = row ? Number(row.dataset.clubRow) : null;
            form.hidden = false;
            form.classList.remove("was-validated");
            form.elements.name.value = row ? row.dataset.name : "";
            form.elements.campus.value = row ? row.dataset.campus : form.elements.campus.options[0].value;
            form.elements.acceptScope.value = row ? row.dataset.scope : "";
            form.elements.contactHint.value = row ? row.dataset.hint || "" : "";
            form.elements.status.value = row ? row.dataset.status : "1";
            form.querySelector("[data-club-form-title]").textContent = row ? "编辑社团" : "新增社团";
            form.scrollIntoView({ block: "center" });
            (row ? form.elements.acceptScope : form.elements.name).focus();
        }

        clubAdmin.addEventListener("click", event => {
            const edit = event.target.closest("[data-club-edit]");
            if (edit) openClubForm(edit.closest("[data-club-row]"));
        });
        clubAdmin.querySelector("[data-club-new]").addEventListener("click", () => openClubForm(null));
        form.querySelector("[data-club-cancel]").addEventListener("click", () => {
            form.hidden = true;
            form.classList.remove("was-validated");
        });

        form.addEventListener("submit", event => {
            event.preventDefault();
            if (!valid(form)) return;
            const creating = editing == null;
            const body = {
                clubId: editing,
                name: form.elements.name.value.trim(),
                campus: form.elements.campus.value,
                acceptScope: form.elements.acceptScope.value.trim(),
                contactHint: form.elements.contactHint.value.trim() || null,
                status: Number(form.elements.status.value)
            };
            withButton(form.querySelector('button[type="submit"]'), async () => {
                await api("/api/admin/club/save", { method: "POST", body });
                toast(creating ? "已新增社团。" : "已保存社团修改。", "success");
                setTimeout(() => location.reload(), 700);
            });
        });
    }

    const reportRoot = document.querySelector("[data-report-root]");
    if (reportRoot) {
        const reportForm = document.querySelector("[data-report-form]");
        // 面板与「查看证据」按钮不能共用属性名，否则选择器会先命中按钮。
        const evidence = document.querySelector("[data-evidence-panel]");
        let handling = null;

        reportRoot.addEventListener("click", event => {
            const claim = ordinaryClick(event, "[data-report-claim]");
            if (claim) {
                event.preventDefault();
                const id = claim.dataset.reportClaim;
                withButton(claim, async () => {
                    await api("/api/admin/report/claim", { method: "POST", operation: "report-claim-" + id,
                        body: { reportId: Number(id) } });
                    toast("已认领举报 #" + id + "，现在可以查看证据并处置。", "success");
                    setTimeout(() => location.reload(), 900);
                });
                return;
            }
            const view = ordinaryClick(event, "[data-report-evidence]");
            if (view) {
                event.preventDefault();
                const id = view.dataset.reportEvidence;
                withButton(view, async () => {
                    const list = await api("/api/admin/report/evidence?reportId=" + encodeURIComponent(id));
                    const items = list.map(item => {
                        const li = node("li");
                        const head = node("div", "evidence-head");
                        head.append(node("span", "", item.senderAlias || "未知发送者"),
                            node("span", "", String(item.createdAt || "").replace("T", " ")));
                        li.append(head, node("p", "evidence-body", item.content || ""));
                        return li;
                    });
                    evidence.querySelector("[data-evidence-scope]").textContent = "#" + id;
                    evidence.querySelector("[data-evidence-list]").replaceChildren(...items);
                    evidence.querySelector("[data-evidence-empty]").hidden = items.length > 0;
                    evidence.hidden = false;
                    evidence.scrollIntoView({ block: "start" });
                });
                return;
            }
            const handle = ordinaryClick(event, "[data-report-handle]");
            if (handle) {
                event.preventDefault();
                handling = Number(handle.dataset.reportHandle);
                reportForm.reset();
                reportForm.classList.remove("was-validated");
                reportForm.hidden = false;
                reportForm.querySelector("[data-report-form-scope]").textContent = "#" + handling;
                reportForm.scrollIntoView({ block: "center" });
                reportForm.elements.action.focus();
            }
        });

        reportForm.querySelector("[data-report-cancel]").addEventListener("click", () => {
            reportForm.hidden = true;
            reportForm.classList.remove("was-validated");
        });
        evidence.querySelector("[data-evidence-close]").addEventListener("click", () => {
            evidence.hidden = true;
        });

        reportForm.addEventListener("submit", event => {
            event.preventDefault();
            if (!valid(reportForm)) return;
            withButton(reportForm.querySelector('button[type="submit"]'), async () => {
                await api("/api/admin/report/handle", { method: "POST", body: {
                    reportId: handling,
                    action: reportForm.elements.action.value,
                    remark: reportForm.elements.remark.value.trim()
                } });
                toast("举报 #" + handling + " 已处置。", "success");
                setTimeout(() => location.reload(), 900);
            });
        });
    }

    const logForm = document.querySelector("#log-form");
    if (logForm) {
        // datetime-local 的值是 2026-12-05T23:00，后端按 yyyy-MM-dd HH:mm:ss 绑定，缺秒会回绑失败。
        function logTimes() {
            for (const local of logForm.querySelectorAll("[data-log-local]")) {
                const hidden = logForm.querySelector('[data-log-hidden="' + local.dataset.logLocal + '"]');
                hidden.value = local.value
                    ? local.value.replace("T", " ") + (local.value.length === 16 ? ":00" : "")
                    : "";
            }
        }

        function logOrderOk() {
            const from = logForm.elements.from.value;
            const to = logForm.elements.to.value;
            if (from && to && to < from) {
                toast("结束时间不能早于开始时间。");
                return false;
            }
            return true;
        }

        logForm.addEventListener("submit", event => {
            logTimes();
            if (!logOrderOk()) event.preventDefault();
        });

        logForm.querySelector("[data-export]").addEventListener("click", event => {
            logTimes();
            if (!logOrderOk()) return;
            const button = event.currentTarget;
            withButton(button, () => api(button.dataset.export + "?" + parameters(logForm), { file: true }));
        });
    }

    const publish = document.querySelector("#publish-form");
    if (publish) {
        const mode = publish.elements.tradeMode;
        const images = publish.elements.images;
        const preview = publish.querySelector("[data-image-preview]");
        const editing = publish.dataset.editing === "true";
        const operation = editing ? "update" : "publish";
        let previews = [];
        function updateMode() {
            for (const group of publish.querySelectorAll("[data-mode]")) {
                const active = group.dataset.mode === mode.value;
                group.hidden = !active;
                const input = group.querySelector("input");
                input.disabled = !active;
                input.required = active;
            }
        }
        updateMode();
        mode.addEventListener("change", updateMode);

        const templatePicker = document.querySelector("[data-template-picker]");
        const templateStatus = templatePicker?.querySelector("[data-template-status]");
        templatePicker?.addEventListener("click", event => {
            const button = event.target.closest("[data-template-id]");
            if (!button) return;
            const templateId = Number(button.dataset.templateId);
            withButton(button, async () => {
                const prefilled = ["title", "categoryId", "courseId", "specKey"]
                    .some(name => publish.elements[name].value.trim() !== "");
                if (prefilled && !confirm("套用模板会覆盖已填写的标题、分类、课程和规格，是否继续？")) return;
                const template = await api("/api/template/detail?templateId=" + templateId);
                publish.elements.title.value = template.title || "";
                publish.elements.categoryId.value = template.categoryId == null ? "" : String(template.categoryId);
                publish.elements.courseId.value = template.courseId == null ? "" : String(template.courseId);
                publish.elements.specKey.value = template.specKey || "";
                publish.elements.templateId.value = String(template.templateId);
                let note = "已套用「" + template.name + "」，最近核对 " + template.checkedAt + "。请核对后提交。";
                if (template.accessoryHint) {
                    if (publish.elements.description.value.trim()) {
                        note += " 已有物品说明未覆盖；配件提示：" + template.accessoryHint;
                    } else {
                        publish.elements.description.value = "配件：" + template.accessoryHint;
                        note += " 配件提示已填入物品说明。";
                    }
                }
                templateStatus.textContent = note;
                for (const option of templatePicker.querySelectorAll("[data-template-id]")) {
                    option.classList.toggle("is-active", option === button);
                }
                publish.dispatchEvent(new Event("input", { bubbles: true }));
                toast("模板已套用，请核对后提交。", "success");
            });
        });

        function keptCount() {
            return editing ? publish.querySelectorAll("[data-keep-image]:checked").length : 0;
        }
        function checkImages() {
            const selected = Array.from(images.files);
            const total = keptCount() + selected.length;
            const bad = total > 5 || selected.some(item => item.size > 2 * 1024 * 1024
                || !["image/jpeg", "image/png", "image/webp"].includes(item.type));
            images.setCustomValidity(bad ? "请选择合规的图片。"
                : total < 1 ? (editing ? "请至少保留或上传 1 张图片。" : "请选择 1 至 5 张图片。") : "");
            return bad || total < 1 ? [] : selected;
        }
        images.addEventListener("change", () => {
            for (const url of previews) URL.revokeObjectURL(url);
            previews = [];
            const thumbnails = checkImages().map((file, index) => {
                const image = node("img");
                const url = URL.createObjectURL(file);
                previews.push(url);
                image.src = url;
                image.alt = index === 0 ? "封面预览" : "图片预览 " + (index + 1);
                return image;
            });
            preview.replaceChildren(...thumbnails);
        });
        publish.addEventListener("input", () => retryKeys.delete(operation));
        publish.addEventListener("change", () => retryKeys.delete(operation));
        publish.addEventListener("submit", event => {
            event.preventDefault();
            checkImages();
            if (!valid(publish)) return;
            const body = new FormData(publish);
            withButton(publish.querySelector('button[type="submit"]'), async () => {
                await api("/api/item/" + operation, { method: "POST", body, operation });
                location.assign(context + "/pages/profile");
            });
        });
    }

    const unreadBadge = document.querySelector("[data-unread-count]");

    async function unreadCount() {
        if (!logout) return;
        try {
            const count = await api("/api/notify/unreadCount");
            unreadBadge.hidden = count <= 0;
            unreadBadge.textContent = count > 99 ? "99+" : count;
            unreadBadge.setAttribute("aria-label", count + " 条未读消息");
        } catch (error) {
            if (error.code === 1002) unreadBadge.hidden = true;
        }
    }
    unreadCount();

    const profile = document.querySelector("[data-profile-items]");
    if (profile) {
        const itemStatuses = Array.from(profile.querySelector("[data-item-statuses]").content.children,
            label => label.textContent);
        const favorites = document.getElementById("favorites");
        const loadFavorites = pageLoader(favorites, "/api/item/favorites", page => {
            favorites.querySelector("[data-favorite-count]").textContent = page.total + " 件";
            const list = favorites.querySelector("[data-favorite-list]");
            list.replaceChildren(...page.list.map(item => {
                const row = node("div", "list-group-item d-flex align-items-center gap-2 flex-wrap");
                const title = node(item.status === 1 ? "a" : "span", "me-auto text-break",
                    item.title || "物品 #" + item.itemId);
                if (item.status === 1) title.href = context + "/pages/items/" + item.itemId;
                const remove = node("button", "btn btn-sm btn-outline-secondary", "取消收藏");
                remove.type = "button";
                remove.onclick = () => withButton(remove, async () => {
                    await api("/api/item/favorite", {method: "POST", operation: "unfavorite:" + item.itemId,
                        body: {itemId: item.itemId, favorite: false}});
                    await loadFavorites();
                });
                row.append(title, node("span", "text-secondary", itemStatuses[item.status] || "暂不可查看"), remove);
                return row;
            }));
            if (!page.total) list.append(node("p", "form-hint", "还没有收藏，去物品广场看看吧。"));
        });
        loadFavorites();
        const tabs = profile.querySelector("[data-status-tabs]");
        let query = new URLSearchParams(location.search);
        let pending;

        function rowFor(item) {
            const row = node("tr");
            const action = node("td", "row-actions");
            const detail = node("a", "", "查看");
            detail.href = context + "/pages/items/" + encodeURIComponent(item.itemId);
            action.append(detail);
            if (profile.dataset.canPublish === "true" && item.status !== 2 && item.status !== 3) {
                const edit = node("a", "", [4, 5].includes(item.status) ? "编辑并重新提交审核" : "编辑");
                edit.href = context + "/pages/items/" + encodeURIComponent(item.itemId) + "/edit";
                action.append(edit);
            }
            if (item.status === 1) {
                const offShelf = node("button", "btn btn-link btn-sm", "下架");
                offShelf.type = "button";
                offShelf.dataset.offShelf = item.itemId;
                action.append(offShelf);
            }
            if (item.status !== 2 && item.status !== 3) {
                const remove = node("button", "btn btn-link btn-sm text-danger", "删除");
                remove.type = "button";
                remove.dataset.itemDelete = item.itemId;
                action.append(remove);
            }
            const mode = item.tradeMode === "consign" ? "低价寄售" : "以物换物";
            row.append(node("td", "", item.title), node("td", "", mode),
                node("td", "", itemStatuses[item.status] || ""), action);
            return row;
        }

        function syncTabs() {
            const status = query.get("status") || "";
            for (const tab of tabs.querySelectorAll("[data-status-filter]")) {
                const active = (tab.dataset.statusFilter || "") === status;
                tab.classList.toggle("btn-primary", active);
                tab.classList.toggle("btn-outline-secondary", !active);
                tab.setAttribute("aria-current", active ? "true" : "false");
            }
        }

        function apply(page) {
            const rows = page.list.map(rowFor);
            profile.querySelector("[data-profile-rows]").replaceChildren(...rows);
            profile.querySelector("[data-profile-table]").hidden = rows.length === 0;
            profile.querySelector("[data-profile-empty]").hidden = rows.length > 0;
            profile.querySelector("[data-total]").textContent = page.total + " 件";
            pager(profile, page, target => {
                const next = new URLSearchParams(query);
                next.set("page", target);
                return context + "/pages/profile?" + next;
            });
            syncTabs();
        }

        async function load() {
            pending?.abort();
            const current = new AbortController();
            pending = current;
            profile.setAttribute("aria-busy", "true");
            try {
                const page = await api("/api/item/my?" + query, { signal: current.signal });
                if (pending !== current) return;
                apply(page);
                history.replaceState(null, "", context + "/pages/profile" + (query.toString() ? "?" + query : ""));
            } catch (error) {
                showError(error);
            } finally {
                if (pending === current) profile.removeAttribute("aria-busy");
            }
        }

        profile.addEventListener("click", event => {
            const tab = ordinaryClick(event, "[data-status-filter]");
            if (tab) {
                event.preventDefault();
                query = new URLSearchParams();
                if (tab.dataset.statusFilter) query.set("status", tab.dataset.statusFilter);
                load();
                return;
            }
            const link = ordinaryClick(event, "a[data-page]");
            if (link) {
                event.preventDefault();
                query.set("page", new URL(link.href).searchParams.get("page") || "1");
                load();
                return;
            }
            const offShelf = event.target.closest("[data-off-shelf]");
            if (offShelf) {
                if (!confirm("下架后物品将不再出现在广场，可以重新编辑后再次提交审核。确认下架？")) return;
                withButton(offShelf, async () => {
                    await api("/api/item/offShelf", { method: "POST", operation: "offShelf:" + offShelf.dataset.offShelf,
                        body: { itemId: Number(offShelf.dataset.offShelf) } });
                    toast("已下架。", "success");
                    await load();
                });
                return;
            }
            const remove = event.target.closest("[data-item-delete]");
            if (remove) {
                if (!confirm("删除后不可恢复，物品将不再展示；已产生的流转记录仍会保留。确认删除？")) return;
                withButton(remove, async () => {
                    await api("/api/item/delete", { method: "POST", operation: "delete:" + remove.dataset.itemDelete,
                        body: { itemId: Number(remove.dataset.itemDelete) } });
                    toast("已删除。", "success");
                    await load();
                });
            }
        });
    }

    const credit = document.querySelector("[data-credit-root]");
    if (credit) {
        function creditRow(entry) {
            const row = node("tr");
            const delta = node("td", "credit-delta " + (entry.delta > 0 ? "is-up" : "is-down"),
                (entry.delta > 0 ? "+" : "") + entry.delta);
            const biz = entry.bizType ? entry.bizType + (entry.bizId == null ? "" : " #" + entry.bizId) : "—";
            row.append(node("td", "", String(entry.createdAt || "—").replace("T", " ")), delta,
                node("td", "", String(entry.balanceAfter == null ? "—" : entry.balanceAfter)),
                node("td", "", entry.reason || "—"), node("td", "", biz));
            return row;
        }

        async function loadCredit(number) {
            credit.setAttribute("aria-busy", "true");
            try {
                const query = new URLSearchParams({ page: number, pageSize: "12" });
                const page = await api("/api/user/credit?" + query);
                const rows = page.list.map(creditRow);
                credit.querySelector("[data-credit-rows]").replaceChildren(...rows);
                credit.querySelector("[data-credit-table]").hidden = rows.length === 0;
                credit.querySelector("[data-credit-empty]").hidden = rows.length > 0;
                credit.querySelector("[data-credit-total]").textContent = page.total + " 条";
                pager(credit, page, target => context + "/pages/profile?credit=" + target);
            } catch (error) {
                credit.querySelector("[data-credit-total]").textContent = "加载失败";
                showError(error);
            } finally {
                credit.removeAttribute("aria-busy");
            }
        }

        credit.addEventListener("click", event => {
            const link = ordinaryClick(event, "a[data-page]");
            if (!link) return;
            event.preventDefault();
            loadCredit(Number(link.dataset.page));
        });

        loadCredit(1);
    }

    const messages = document.querySelector("[data-messages]");
    if (messages) {
        let pageNumber = Number(messages.dataset.page);
        const pageSize = messages.dataset.pageSize;
        let pending;
        async function loadMessages(number) {
            pending?.abort();
            const current = new AbortController();
            pending = current;
            const query = new URLSearchParams(location.search);
            query.set("page", number);
            query.set("pageSize", pageSize);
            const page = await api("/api/notify/list?" + query, { signal: current.signal });
            if (pending !== current) return;
            pageNumber = page.page;
            const rows = page.list.map(notice => {
                const row = node("tr");
                const text = node("td");
                text.append(node("strong", "", notice.title), node("p", "notification-content", notice.content));
                const action = node("td");
                if (!notice.isRead) {
                    const read = node("button", "btn btn-link btn-sm", "标为已读");
                    read.type = "button";
                    read.dataset.read = notice.notifyId;
                    action.append(read);
                }
                row.append(text, node("td", "", notice.isRead ? "已读" : "未读"), action);
                return row;
            });
            messages.querySelector("[data-message-rows]").replaceChildren(...rows);
            messages.querySelector("[data-message-table]").hidden = rows.length === 0;
            messages.querySelector("[data-message-empty]").hidden = rows.length > 0;
            messages.querySelector("[data-total]").textContent = page.total + " 条";
            pager(messages, page, target => {
                query.set("page", target);
                return context + "/pages/messages?" + query;
            });
        }
        messages.addEventListener("click", event => {
            const page = ordinaryClick(event, "a[data-page]");
            if (page) {
                event.preventDefault();
                loadMessages(Number(page.dataset.page)).catch(showError);
                return;
            }
            const button = event.target.closest("[data-read], [data-read-all]");
            if (!button) return;
            withButton(button, async () => {
                const id = button.dataset.read;
                const path = id ? "/api/notify/read" : "/api/notify/readAll";
                await api(path, { method: "POST", body: id ? { notifyId: Number(id) } : {},
                    operation: id ? "read:" + id : "readAll" });
                await Promise.all([loadMessages(pageNumber), unreadCount()]);
            });
        });
    }

    function datesValid(form) {
        form.elements.to.setCustomValidity(form.elements.to.value < form.elements.from.value
            && form.elements.to.value ? "结束日期应在开始日期之后。" : "");
        return valid(form);
    }

    function download(button, form) {
        if (!datesValid(form)) return;
        withButton(button, () => api(button.dataset.export + "?" + parameters(form), { file: true }));
    }

    const ledger = document.querySelector("#ledger-form");
    if (ledger) {
        const section = document.querySelector("[data-ledger-list]");
        const refresh = pageLoader(section, () => "/api/donation/list?status=2&" + parameters(ledger), data => {
            section.querySelector("[data-ledger-count]").textContent = data.total ? "共 " + data.total + " 条" : "所选日期暂无入库记录。";
            section.querySelector("tbody").replaceChildren(...data.list.map(row => {
                const tr = node("tr");
                for (const value of [row.donationId, row.itemTitle, row.receivedAt,
                    ["未生成","生成中","可下载","生成失败"][row.certificateStatus]])
                    tr.append(node("td", "", value));
                return tr;
            }));
        });
        ledger.addEventListener("change", () => {
            if (ledger.reportValidity()) refresh(1);
        });
        refresh();
    }
    ledger?.addEventListener("submit", event => {
        event.preventDefault();
        download(ledger.querySelector("[data-export]"), ledger);
    });

    const stats = document.querySelector("#stats-form");
    if (stats) {
        const aggregation = { publish: "有效发布", complete: "完成流转", donation: "捐赠入库", demand: "有效求物" };
        const modeLabels = { exchange: "以物换物", consign: "低价寄售" };
        const numberFormat = new Intl.NumberFormat("zh-CN");
        const color = ["#0e7863", "#85b69f"];
        const palette = ["#0e7863", "#85b69f", "#3d8f7d", "#b7d8c8", "#6aaea0", "#2f6f63", "#d9ab5a", "#8fb7a9"];
        const charts = document.querySelector("[data-charts]");
        const empty = document.querySelector("[data-stats-empty]");
        const status = document.querySelector("[data-stats-status]");
        const trendPanel = document.querySelector("#trend-chart");
        const modePanel = document.querySelector("#mode-chart");
        const categoryPanel = document.querySelector("#category-chart");
        const funnelPanel = document.querySelector("#funnel-chart");
        const noMode = document.querySelector("[data-no-distribution]");
        const noCategory = document.querySelector("[data-no-category-distribution]");
        const noFunnel = document.querySelector("[data-no-funnel]");
        const categoryLabels = new Map(Array.from(
            document.querySelector("[data-stats-category-labels]")?.options || [],
            option => [option.value, option.textContent.trim()]));
        let trendChart;
        let modeChart;
        let categoryChart;
        let funnelChart;
        let pending;

        function setMetric(key, text) {
            const target = document.querySelector('[data-metric="' + key + '"]');
            if (target) target.textContent = text;
        }

        function ratioText(value) {
            if (value === null || value === undefined || value === "") return "暂无数据";
            const number = Number(value);
            return Number.isFinite(number) ? (number * 100).toFixed(2) + "%" : "暂无数据";
        }

        function secondsText(value) {
            if (value === null || value === undefined || value === "") return "暂无数据";
            const total = Number(value);
            if (!Number.isFinite(total)) return "暂无数据";
            if (total < 60) return Math.round(total) + " 秒";
            if (total < 3600) return Math.floor(total / 60) + " 分 " + Math.round(total % 60) + " 秒";
            return Math.floor(total / 3600) + " 小时 " + Math.round((total % 3600) / 60) + " 分";
        }

        function renderOverview(overview) {
            const data = overview || {};
            const counts = {
                publish: data.publishCount, complete: data.completeCount, donation: data.donationCount,
                breach: data.breachCount, demand: data.demandCount, responded: data.respondedCount
            };
            for (const [key, value] of Object.entries(counts)) setMetric(key, numberFormat.format(Number(value) || 0));
            for (const key of ["responseRate", "appointmentCompleteRate", "verifyRate"]) setMetric(key, ratioText(data[key]));
            setMetric("firstResponseSeconds", secondsText(data.firstResponseSeconds));
        }

        function clearChart(chart) {
            if (chart) chart.clear();
        }

        function render(overview, points, funnel) {
            const daily = new Map();
            const modes = new Map();
            const categories = new Map();
            for (const point of points || []) {
                const value = Number(point.value);
                if (!Number.isFinite(value)) continue;
                if (point.dimension === "total") {
                    if (!daily.has(point.date)) daily.set(point.date, {});
                    if (point.dimensionKey === "publish" || point.dimensionKey === "complete") {
                        daily.get(point.date)[point.dimensionKey] = value;
                    }
                } else if (point.dimension === "mode" && Object.hasOwn(modeLabels, point.dimensionKey)) {
                    modes.set(point.dimensionKey, (modes.get(point.dimensionKey) || 0) + value);
                } else if (point.dimension === "category") {
                    const key = String(point.dimensionKey);
                    categories.set(key, (categories.get(key) || 0) + value);
                }
            }
            renderOverview(overview);
            status.textContent = daily.size ? "已更新 " + daily.size + " 天的数据" : "暂无统计";
            empty.hidden = daily.size > 0;
            charts.hidden = daily.size === 0;
            if (!daily.size) {
                clearChart(trendChart);
                clearChart(modeChart);
                clearChart(categoryChart);
                clearChart(funnelChart);
                modePanel.hidden = true;
                categoryPanel.hidden = true;
                funnelPanel.hidden = true;
                noMode.hidden = true;
                noCategory.hidden = true;
                noFunnel.hidden = true;
                return;
            }

            const dates = Array.from(daily.keys()).sort();
            trendChart ??= echarts.init(trendPanel);
            trendChart.setOption({
                color, animationDuration: 300, aria: { enabled: true },
                legend: { bottom: 0 },
                grid: { top: 18, left: 12, right: 12, bottom: 40, containLabel: true },
                tooltip: { trigger: "axis", renderMode: "richText" },
                xAxis: { type: "category", data: dates, axisLabel: { formatter: value => value.slice(5) } },
                yAxis: { type: "value", minInterval: 1 },
                series: ["publish", "complete"].map(key => ({
                    name: aggregation[key], type: "bar", barMaxWidth: 30, data: dates.map(date => daily.get(date)[key] || 0)
                }))
            }, true);
            trendChart.resize();

            const distribution = Array.from(modes).filter(([, value]) => value > 0)
                .map(([key, value]) => ({ name: modeLabels[key], value }));
            modePanel.hidden = !distribution.length;
            noMode.hidden = distribution.length > 0;
            if (distribution.length) {
                modeChart ??= echarts.init(modePanel);
                modeChart.setOption({
                    color, animationDuration: 300, aria: { enabled: true },
                    tooltip: { trigger: "item", renderMode: "richText" },
                    legend: { bottom: 0 },
                    series: [{ type: "pie", radius: ["44%", "72%"], center: ["50%", "45%"], label: { show: false }, data: distribution }]
                }, true);
                modeChart.resize();
            } else {
                clearChart(modeChart);
            }

            const categoryDistribution = Array.from(categories).filter(([, value]) => value > 0)
                .sort((left, right) => right[1] - left[1])
                .map(([key, value]) => ({ name: categoryLabels.get(key) || ("分类#" + key), value }));
            categoryPanel.hidden = !categoryDistribution.length;
            noCategory.hidden = categoryDistribution.length > 0;
            if (categoryDistribution.length) {
                categoryChart ??= echarts.init(categoryPanel);
                categoryChart.setOption({
                    color: palette, animationDuration: 300, aria: { enabled: true },
                    tooltip: { trigger: "item", renderMode: "richText" },
                    legend: { type: "scroll", bottom: 0 },
                    series: [{ type: "pie", radius: ["40%", "68%"], center: ["50%", "44%"], label: { show: false }, data: categoryDistribution }]
                }, true);
                categoryChart.resize();
            } else {
                clearChart(categoryChart);
            }

            const stages = (funnel || []).map(point => ({
                name: point.stage || "未命名阶段", value: Number(point.count) || 0
            }));
            const hasFunnel = stages.some(stage => stage.value > 0);
            funnelPanel.hidden = !hasFunnel;
            noFunnel.hidden = hasFunnel;
            if (hasFunnel) {
                funnelChart ??= echarts.init(funnelPanel);
                funnelChart.setOption({
                    color: ["#0e7863"], animationDuration: 300, aria: { enabled: true },
                    tooltip: { trigger: "axis", axisPointer: { type: "shadow" }, renderMode: "richText" },
                    grid: { top: 14, left: 12, right: 48, bottom: 12, containLabel: true },
                    xAxis: { type: "value", minInterval: 1 },
                    yAxis: { type: "category", inverse: true, data: stages.map(stage => stage.name), axisLabel: { interval: 0 } },
                    series: [{
                        name: "流转单数", type: "bar", barMaxWidth: 26,
                        data: stages.map(stage => stage.value),
                        label: { show: true, position: "right" }
                    }]
                }, true);
                funnelChart.resize();
            } else {
                clearChart(funnelChart);
            }
        }

        async function refreshStats() {
            pending?.abort();
            const current = new AbortController();
            pending = current;
            stats.setAttribute("aria-busy", "true");
            try {
                const query = parameters(stats);
                const [overview, points, funnel] = await Promise.all([
                    api("/api/admin/stats/overview?" + query, { signal: current.signal }),
                    api("/api/admin/stats/trend?" + query, { signal: current.signal }),
                    api("/api/admin/stats/funnel?" + query, { signal: current.signal })
                ]);
                if (pending === current) render(overview, points, funnel);
            } catch (error) {
                showError(error);
            } finally {
                if (pending === current) stats.removeAttribute("aria-busy");
            }
        }

        const responsiveCharts = new ResizeObserver(() => {
            if (charts.hidden) return;
            trendChart?.resize();
            if (!modePanel.hidden) modeChart?.resize();
            if (!categoryPanel.hidden) categoryChart?.resize();
            if (!funnelPanel.hidden) funnelChart?.resize();
        });
        responsiveCharts.observe(trendPanel);
        responsiveCharts.observe(modePanel);
        responsiveCharts.observe(categoryPanel);
        responsiveCharts.observe(funnelPanel);
        stats.addEventListener("submit", event => {
            event.preventDefault();
            if (datesValid(stats)) refreshStats();
        });
        const exportButton = stats.querySelector("[data-export]");
        exportButton.addEventListener("click", () => download(exportButton, stats));
        refreshStats();
    }

    const departure = document.querySelector("[data-departure]");
    if (departure) {
        const form = document.querySelector("#departure-form");
        const formTitle = departure.querySelector("[data-departure-form-title]");
        const resetButton = departure.querySelector("[data-departure-reset]");
        const listIdField = form.elements.namedItem("listId");
        const nameField = form.elements.namedItem("name");
        const deadlineField = form.elements.namedItem("deadline");
        const clubField = form.elements.namedItem("clubId");
        const picker = departure.querySelector("[data-departure-items]");
        const pickerEmpty = departure.querySelector("[data-departure-items-empty]");
        const listSection = departure.querySelector("[data-departure-list]");
        const rows = departure.querySelector("[data-departure-rows]");
        const table = departure.querySelector("[data-departure-table]");
        const empty = departure.querySelector("[data-departure-empty]");
        const total = departure.querySelector("[data-departure-total]");
        const statusFilter = departure.querySelector("[data-departure-status]");
        const detail = departure.querySelector("[data-departure-detail]");
        const detailTitle = departure.querySelector("[data-departure-detail-title]");
        const detailMeta = departure.querySelector("[data-departure-detail-meta]");
        const detailItems = departure.querySelector("[data-departure-detail-items]");
        const closeButton = departure.querySelector("[data-departure-close]");
        const listStates = { 0: "进行中", 1: "已处理", 2: "已关闭" };
        const itemStates = { 0: "待处理", 1: "已流转", 2: "转捐待审", 3: "转捐被拒", 4: "不符合条件" };
        const campusLabels = new Map(Array.from(
            departure.querySelector("[data-departure-campus-labels]")?.options || [],
            option => [option.value, option.textContent.trim()]));
        const clubOptions = Array.from(clubField.options).filter(option => option.value !== "");
        let available = [];
        let entries = [];
        let detailListId = null;

        function stamp(value) {
            return value ? String(value).replace("T", " ") : "";
        }

        function deadlineValue(value) {
            if (!value) return "";
            const text = String(value).replace(" ", "T");
            return text.length > 16 ? text.slice(0, 16) : text;
        }

        function payloadDeadline(value) {
            if (!value) return "";
            const text = value.length === 16 ? value + ":00" : value;
            return text.replace("T", " ");
        }

        function itemMeta(item) {
            const price = item.tradeMode === "consign" ? "¥" + item.price : "以物换物";
            const campus = campusLabels.get(item.campus) || "";
            return campus ? price + " · " + campus : price;
        }

        function freshEntry(item) {
            return {
                itemId: item.itemId, title: item.title, meta: itemMeta(item),
                fixed: false, selected: false, authorized: false, clubId: "", clubName: "", lockedAuth: false
            };
        }

        function renderPicker() {
            picker.replaceChildren(...entries.map(entry => {
                const card = node("div", "departure-option");
                card.dataset.departureOption = "";
                card.dataset.itemId = String(entry.itemId);
                if (entry.selected) card.classList.add("is-selected");
                const main = node("div", "departure-option-main");
                if (entry.fixed) {
                    main.append(node("span", "departure-option-fixed", "已包含"));
                    const text = node("div", "departure-option-text");
                    text.append(node("strong", "", entry.title));
                    text.append(node("small", "departure-option-meta", entry.meta + " · 不可移除"));
                    main.append(text);
                } else {
                    const box = node("input", "form-check-input");
                    box.type = "checkbox";
                    box.name = "itemIds";
                    box.value = String(entry.itemId);
                    box.id = "dep-item-" + entry.itemId;
                    box.checked = entry.selected;
                    box.dataset.departureSelect = "";
                    const label = node("label", "departure-option-label");
                    label.htmlFor = box.id;
                    label.append(node("strong", "", entry.title));
                    label.append(node("small", "departure-option-meta", entry.meta));
                    main.append(box, label);
                }
                const auth = node("div", "departure-auth");
                const authToggle = node("label", "departure-auth-toggle");
                const authBox = node("input", "form-check-input");
                authBox.type = "checkbox";
                authBox.checked = !!entry.authorized;
                authBox.disabled = !!entry.lockedAuth;
                authBox.dataset.departureAuthorized = "";
                authBox.setAttribute("aria-label", "授权到期转捐：" + entry.title);
                authToggle.append(authBox, node("span", "", "授权到期转捐"));
                auth.append(authToggle);
                const clubSelect = node("select", "form-select form-select-sm");
                clubSelect.dataset.departureItemClub = "";
                clubSelect.setAttribute("aria-label", "接收社团：" + entry.title);
                clubSelect.disabled = !!entry.lockedAuth;
                const defaultOption = node("option", "", "使用默认社团");
                defaultOption.value = "";
                clubSelect.append(defaultOption);
                for (const clubOption of clubOptions) {
                    const copy = node("option", "", clubOption.textContent.trim());
                    copy.value = clubOption.value;
                    clubSelect.append(copy);
                }
                if (entry.clubId && !Array.from(clubSelect.options).some(option => option.value === entry.clubId)) {
                    const historical = node("option", "", entry.clubName || ("社团#" + entry.clubId));
                    historical.value = entry.clubId;
                    clubSelect.append(historical);
                }
                clubSelect.value = entry.clubId || "";
                auth.append(clubSelect);
                card.append(main, auth);
                return card;
            }));
            pickerEmpty.hidden = entries.length > 0;
        }

        async function loadAvailable() {
            try {
                const page = await api("/api/item/my?status=1&page=1&pageSize=100");
                available = page.list || [];
                if (!listIdField.value) {
                    entries = available.map(freshEntry);
                } else {
                    const known = new Set(entries.map(entry => String(entry.itemId)));
                    for (const item of available) {
                        if (!known.has(String(item.itemId))) {
                            entries.push(freshEntry(item));
                            known.add(String(item.itemId));
                        }
                    }
                }
                renderPicker();
            } catch (error) {
                showError(error);
            }
        }

        function listRow(row) {
            const tr = node("tr");
            tr.dataset.departureRow = String(row.listId);
            const nameCell = node("td");
            const link = node("a", "", row.name || "未命名清单");
            link.href = "#" + row.listId;
            link.dataset.departureOpen = String(row.listId);
            nameCell.append(link);
            const actions = node("td", "row-actions");
            const view = node("button", "btn btn-link btn-sm", "详情");
            view.type = "button";
            view.dataset.departureOpen = String(row.listId);
            actions.append(view);
            if (row.status === 0) {
                const edit = node("button", "btn btn-link btn-sm", "编辑");
                edit.type = "button";
                edit.dataset.departureEdit = String(row.listId);
                actions.append(edit);
            }
            tr.append(nameCell, node("td", "", stamp(row.deadline)), node("td", "", listStates[row.status] || "未知"),
                node("td", "", String(row.itemCount)), node("td", "", String(row.authorizedCount)), actions);
            return tr;
        }

        async function loadList(pageNumber = 1) {
            const query = new URLSearchParams({ page: String(pageNumber), pageSize: "10" });
            if (statusFilter.value) query.set("status", statusFilter.value);
            try {
                const page = await api("/api/departure/my?" + query);
                if (page.page > Math.max(1, page.pages)) return loadList(Math.max(1, page.pages));
                rows.replaceChildren(...page.list.map(listRow));
                table.hidden = page.list.length === 0;
                empty.hidden = page.list.length > 0;
                total.textContent = page.total + " 份";
                pager(listSection, page, number => "#" + number);
            } catch (error) {
                showError(error);
            }
        }

        function detailRow(entry) {
            const tr = node("tr");
            const cell = node("td");
            if (entry.item) {
                const link = node("a", "", entry.item.title);
                link.href = context + "/pages/items/" + encodeURIComponent(entry.item.itemId);
                cell.append(link);
            } else {
                cell.append(node("span", "", "物品已删除"));
            }
            tr.append(cell, node("td", "", itemStates[entry.status] || "未知"),
                node("td", "", entry.authorized ? "已授权" : "未授权"),
                node("td", "", entry.clubName || "未指定"));
            return tr;
        }

        async function openDetail(listId) {
            try {
                const view = await api("/api/departure/detail?listId=" + encodeURIComponent(listId));
                detailListId = view.listId;
                detail.hidden = false;
                detailTitle.textContent = view.name || "清单详情";
                detailMeta.textContent = "截止 " + stamp(view.deadline) + " · " + (listStates[view.status] || "未知")
                    + " · 共 " + view.itemCount + " 件，其中 " + view.authorizedCount + " 件已授权转捐";
                detailItems.replaceChildren(...view.items.map(detailRow));
                closeButton.hidden = view.status !== 0;
                closeButton.disabled = view.status !== 0;
                detail.scrollIntoView({ behavior: "smooth", block: "nearest" });
            } catch (error) {
                showError(error);
            }
        }

        function resetForm() {
            form.reset();
            listIdField.value = "";
            form.classList.remove("was-validated");
            formTitle.textContent = "新建清单";
            resetButton.hidden = true;
            entries = available.map(freshEntry);
            renderPicker();
        }

        function editEntries(view) {
            const result = [];
            const known = new Set();
            const availableById = new Map(available.map(item => [String(item.itemId), item]));
            for (const detail of view.items || []) {
                const item = detail.item;
                const itemId = item ? Number(item.itemId) : Number(detail.id);
                const key = String(itemId);
                if (known.has(key)) continue;
                known.add(key);
                const match = item ? availableById.get(String(item.itemId)) : null;
                const editable = detail.status === 0 && !!match;
                result.push({
                    itemId,
                    title: item ? item.title : "物品#" + itemId,
                    meta: item ? itemMeta(item) : "历史明细",
                    fixed: !match || detail.status !== 0,
                    selected: true,
                    authorized: !!detail.authorized,
                    clubId: detail.clubId ? String(detail.clubId) : "",
                    clubName: detail.clubName || "",
                    lockedAuth: !editable
                });
            }
            for (const item of available) {
                if (!known.has(String(item.itemId))) {
                    result.push(freshEntry(item));
                    known.add(String(item.itemId));
                }
            }
            return result;
        }

        async function startEdit(listId) {
            try {
                const view = await api("/api/departure/detail?listId=" + encodeURIComponent(listId));
                if (view.status !== 0) {
                    toast("只有进行中的清单可以编辑。");
                    return;
                }
                listIdField.value = String(view.listId);
                nameField.value = view.name || "";
                deadlineField.value = deadlineValue(view.deadline);
                clubField.value = view.clubId ? String(view.clubId) : "";
                entries = editEntries(view);
                renderPicker();
                form.classList.remove("was-validated");
                formTitle.textContent = "编辑清单 #" + view.listId;
                resetButton.hidden = false;
                form.scrollIntoView({ behavior: "smooth", block: "start" });
                nameField.focus({ preventScroll: true });
            } catch (error) {
                showError(error);
            }
        }

        picker.addEventListener("change", event => {
            const optionElement = event.target.closest("[data-departure-option]");
            if (!optionElement) return;
            const entry = entries.find(candidate => String(candidate.itemId) === optionElement.dataset.itemId);
            if (!entry) return;
            if (event.target.matches("[data-departure-select]")) {
                entry.selected = event.target.checked;
                optionElement.classList.toggle("is-selected", entry.selected);
            } else if (event.target.matches("[data-departure-authorized]")) {
                entry.authorized = event.target.checked;
            } else if (event.target.matches("[data-departure-item-club]")) {
                entry.clubId = event.target.value;
            }
        });

        form.addEventListener("submit", event => {
            event.preventDefault();
            if (!valid(form)) return;
            const items = [];
            for (const entry of entries) {
                if (!entry.selected) continue;
                const item = { itemId: Number(entry.itemId), authorized: !!entry.authorized };
                if (entry.clubId) item.clubId = Number(entry.clubId);
                items.push(item);
            }
            if (items.length === 0) {
                toast("至少选择一件在售物品。");
                picker.querySelector("[data-departure-select]")?.focus();
                return;
            }
            const missingClub = entries.find(entry => entry.selected && entry.authorized
                && !entry.clubId && !clubField.value);
            if (missingClub) {
                toast("授权到期转捐时，请为每件物品选择接收社团或设置默认社团。");
                const select = picker.querySelector('[data-item-id="' + missingClub.itemId + '"] [data-departure-item-club]');
                if (select && !select.disabled) select.focus();
                else clubField.focus();
                return;
            }
            if (new Date(deadlineField.value).getTime() <= Date.now()) {
                toast("截止时间必须晚于当前时间。");
                deadlineField.focus();
                return;
            }
            const body = {
                name: nameField.value.trim(),
                deadline: payloadDeadline(deadlineField.value),
                items
            };
            if (listIdField.value) body.listId = Number(listIdField.value);
            if (clubField.value) body.clubId = Number(clubField.value);
            const submit = departure.querySelector("[data-departure-submit]");
            withButton(submit, async () => {
                const summary = await api("/api/departure/save", { method: "POST", body, operation: "departure-save" });
                toast("清单已保存，共 " + summary.itemCount + " 件物品。", "success");
                resetForm();
                await loadAvailable();
                await loadList();
                await openDetail(summary.listId);
            });
        });

        resetButton.addEventListener("click", resetForm);

        listSection.addEventListener("click", event => {
            const open = ordinaryClick(event, "[data-departure-open]");
            if (open) {
                event.preventDefault();
                openDetail(open.dataset.departureOpen);
                return;
            }
            const edit = ordinaryClick(event, "[data-departure-edit]");
            if (edit) {
                startEdit(edit.dataset.departureEdit);
                return;
            }
            const page = ordinaryClick(event, "[data-pager] a[data-page]");
            if (page) {
                event.preventDefault();
                loadList(Number(page.dataset.page));
            }
        });

        statusFilter.addEventListener("change", () => loadList(1));

        closeButton.addEventListener("click", () => {
            if (!detailListId || closeButton.disabled) return;
            withButton(closeButton, async () => {
                await api("/api/departure/close", { method: "POST", body: { listId: detailListId }, operation: "departure-close" });
                toast("清单已关闭，未生成申请的明细不再占用物品。", "success");
                await loadList();
                await openDetail(detailListId);
            });
        });

        loadAvailable();
        loadList();
    }

    const marketRef = document.querySelector("[data-market-reference]");
    if (marketRef) {
        const body = marketRef.querySelector("[data-market-body]");
        const query = new URLSearchParams();
        if (marketRef.dataset.specKey) query.set("specKey", marketRef.dataset.specKey);
        if (marketRef.dataset.courseId) query.set("courseId", marketRef.dataset.courseId);
        if (marketRef.dataset.categoryId) query.set("categoryId", marketRef.dataset.categoryId);
        const marketTime = value => value ? String(value).replace("T", " ") : "—";
        (async () => {
            try {
                const view = await api("/api/market/price?" + query);
                const size = view && view.sampleSize != null ? Number(view.sampleSize) : 0;
                body.replaceChildren();
                if (!view || view.insufficient === true || !(size >= 5)) {
                    body.append(node("p", "form-hint market-insufficient",
                        "样本不足：近 180 天有效成交 " + (Number.isFinite(size) ? size : 0)
                        + " 笔，至少需要 5 笔；当前不展示均价、区间和样本时间。"));
                    return;
                }
                if (view.mean == null || view.min == null || view.max == null) {
                    body.append(node("p", "form-hint", "成交参考数据暂不完整，请稍后重试。"));
                    return;
                }
                const facts = node("dl", "item-facts market-facts");
                facts.append(node("dt", "", "均价"), node("dd", "market-price", "¥" + Number(view.mean).toFixed(2)));
                facts.append(node("dt", "", "最低–最高区间"),
                    node("dd", "", "¥" + Number(view.min).toFixed(2) + " – ¥" + Number(view.max).toFixed(2)));
                facts.append(node("dt", "", "有效样本量"), node("dd", "", size + " 笔"));
                facts.append(node("dt", "", "成交时间"),
                    node("dd", "", marketTime(view.startAt) + " 至 " + marketTime(view.endAt)));
                body.append(facts);
            } catch (error) {
                body.textContent = "成交参考暂时不可用，请稍后重试。";
                showError(error);
            }
        })();
    }

    const donationPage = document.querySelector("[data-donation]");
    if (donationPage) {
        const role = donationPage.dataset.role || "";
        const listPanel = donationPage.querySelector("[data-donation-list]");
        const rows = donationPage.querySelector("[data-donation-rows]");
        const table = donationPage.querySelector("[data-donation-table]");
        const empty = donationPage.querySelector("[data-donation-empty]");
        const total = donationPage.querySelector("[data-donation-total]");
        const statusFilter = donationPage.querySelector("[data-donation-status]");
        const applyForm = document.querySelector("#donation-apply-form");
        const applySubmit = applyForm?.querySelector("[data-donation-submit]");
        const itemSelect = applyForm?.elements.namedItem("itemId");
        const clubSelect = applyForm?.elements.namedItem("clubId");
        const itemsHint = applyForm?.querySelector("[data-donation-items-hint]");
        const statusLabels = { 0: "待审核", 1: "待收货", 2: "已入库", 3: "已拒收", 4: "已撤销" };
        const statusClasses = {
            0: "dict-status is-pending", 1: "dict-status is-doing", 2: "dict-status",
            3: "dict-status is-fail", 4: "dict-status is-off"
        };
        const certificateLabels = { 0: "未到出证", 1: "生成中", 2: "可下载", 3: "生成失败（系统自动重试）" };
        let pageNumber = 1;

        function donationTime(value) {
            return value ? String(value).replace("T", " ") : "—";
        }

        function syncApplyButton() {
            if (applySubmit) applySubmit.disabled = !itemSelect || itemSelect.options.length <= 1;
        }

        async function loadAvailableItems() {
            if (!applyForm) return;
            const previous = itemSelect.value;
            const placeholder = node("option", "", "请选择我的在售物品");
            placeholder.value = "";
            itemSelect.replaceChildren(placeholder);
            itemsHint.hidden = false;
            itemsHint.textContent = "正在加载我的在售物品…";
            syncApplyButton();
            try {
                const page = await api("/api/item/my?status=1&page=1&pageSize=100");
                const list = page.list || [];
                for (const item of list) {
                    const option = node("option", "", item.title);
                    option.value = String(item.itemId);
                    itemSelect.append(option);
                }
                if (previous && list.some(item => String(item.itemId) === previous)) itemSelect.value = previous;
                if (list.length === 0) {
                    itemsHint.textContent = "你当前没有在售物品，请先发布并通过审核后再来申请。";
                } else {
                    itemsHint.hidden = true;
                }
            } catch (error) {
                itemsHint.textContent = "我的在售物品加载失败，请稍后重试。";
                showError(error);
            } finally {
                syncApplyButton();
            }
        }

        function donationAction(label, property, id) {
            const button = node("button", "btn btn-link btn-sm", label);
            button.type = "button";
            button.dataset[property] = String(id);
            return button;
        }

        function donationRow(row) {
            const tr = node("tr");
            tr.dataset.donationRow = String(row.donationId);
            const itemCell = node("td");
            const link = node("a", "", row.itemTitle || ("物品 #" + row.itemId));
            link.href = context + "/pages/items/" + encodeURIComponent(row.itemId);
            itemCell.append(link);
            const clubCell = node("td", "", row.clubName || "—");
            const statusCell = node("td");
            statusCell.append(node("span", statusClasses[row.status] || "dict-status is-off", statusLabels[row.status] || "未知"));
            const certificateCell = node("td", "", certificateLabels[row.certificateStatus] ?? "—");
            const receivedCell = node("td", "cell-nowrap", donationTime(row.receivedAt));
            const actions = node("td", "row-actions");
            if (row.status === 0 && (role === "club" || role === "admin")) {
                actions.append(donationAction("通过", "donationPass", row.donationId),
                    donationAction("拒收", "donationReject", row.donationId));
            }
            if ((row.status === 0 || row.status === 1) && (role === "student" || role === "admin")) {
                actions.append(donationAction("撤销", "donationCancel", row.donationId));
            }
            if (row.status === 1 && (role === "club" || role === "admin")) {
                actions.append(donationAction("登记入库", "donationReceive", row.donationId));
            }
            if (row.status === 2 && row.certificateStatus === 2) {
                actions.append(donationAction("下载凭证", "donationCert", row.donationId));
            }
            if (!actions.childElementCount) actions.append(node("span", "audit-result", "—"));
            tr.append(itemCell, clubCell, statusCell, certificateCell, receivedCell, actions);
            return tr;
        }

        async function loadDonations(number = 1) {
            const query = new URLSearchParams({ page: String(number), pageSize: "10" });
            if (statusFilter.value !== "") query.set("status", statusFilter.value);
            try {
                const page = await api("/api/donation/list?" + query);
                if (page.page > Math.max(1, page.pages)) return loadDonations(Math.max(1, page.pages));
                const list = page.list || [];
                pageNumber = page.page || number;
                rows.replaceChildren(...list.map(donationRow));
                table.hidden = list.length === 0;
                empty.hidden = list.length > 0;
                total.textContent = (page.total ?? 0) + " 条";
                pager(listPanel, page, target => "#" + target);
            } catch (error) {
                showError(error);
            }
        }

        if (applyForm) {
            applyForm.addEventListener("submit", event => {
                event.preventDefault();
                if (!itemSelect || itemSelect.options.length <= 1) {
                    toast("你当前没有在售物品，请先发布并通过审核。");
                    return;
                }
                if (!valid(applyForm)) return;
                const body = { itemId: Number(itemSelect.value), clubId: Number(clubSelect.value) };
                withButton(applySubmit, async () => {
                    await api("/api/donation/apply", { method: "POST", body, operation: "donation-apply" });
                    toast("捐赠申请已提交，等待接收社团审核。", "success");
                    applyForm.reset();
                    applyForm.classList.remove("was-validated");
                    await loadAvailableItems();
                    await loadDonations(1);
                }).then(syncApplyButton);
            });
        }

        statusFilter.addEventListener("change", () => loadDonations(1));

        donationPage.addEventListener("click", event => {
            const pageLink = ordinaryClick(event, "[data-donation-list] [data-pager] a[data-page]");
            if (pageLink) {
                event.preventDefault();
                loadDonations(Number(pageLink.dataset.page));
                return;
            }
            const passButton = ordinaryClick(event, "[data-donation-pass]");
            if (passButton) {
                const id = passButton.dataset.donationPass;
                withButton(passButton, async () => {
                    await api("/api/donation/audit", {
                        method: "POST", operation: "donation-audit-" + id + "-pass",
                        body: { donationId: Number(id), pass: true }
                    });
                    toast("审核通过，申请已进入待收货。", "success");
                    await loadDonations(pageNumber);
                });
                return;
            }
            const rejectButton = ordinaryClick(event, "[data-donation-reject]");
            if (rejectButton) {
                const id = rejectButton.dataset.donationReject;
                const input = window.prompt("请填写拒收原因（必填，最多 255 字）。取消不会提交。", "");
                if (input === null) return;
                const remark = input.trim();
                if (!remark) {
                    toast("请填写拒收原因。");
                    return;
                }
                if (remark.length > 255) {
                    toast("拒收原因不能超过 255 字。");
                    return;
                }
                withButton(rejectButton, async () => {
                    await api("/api/donation/audit", {
                        method: "POST", operation: "donation-audit-" + id + "-reject",
                        body: { donationId: Number(id), pass: false, remark }
                    });
                    toast("已拒收，物品占用已释放。", "success");
                    await loadDonations(pageNumber);
                });
                return;
            }
            const cancelButton = ordinaryClick(event, "[data-donation-cancel]");
            if (cancelButton) {
                const id = cancelButton.dataset.donationCancel;
                const input = window.prompt("可选：填写撤销原因（最多 255 字）。取消不会撤销申请。", "");
                if (input === null) return;
                const reason = input.trim();
                if (reason.length > 255) {
                    toast("撤销原因不能超过 255 字。");
                    return;
                }
                withButton(cancelButton, async () => {
                    const body = { donationId: Number(id) };
                    if (reason) body.reason = reason;
                    await api("/api/donation/cancel", { method: "POST", operation: "donation-cancel-" + id, body });
                    toast("捐赠申请已撤销。", "success");
                    await loadDonations(pageNumber);
                });
                return;
            }
            const receiveButton = ordinaryClick(event, "[data-donation-receive]");
            if (receiveButton) {
                const id = receiveButton.dataset.donationReceive;
                if (!window.confirm("确认已实际收到该物品并登记入库？入库后不可撤销，系统将开始生成捐赠凭证。")) return;
                withButton(receiveButton, async () => {
                    await api("/api/donation/receive", {
                        method: "POST", operation: "donation-receive-" + id,
                        body: { donationId: Number(id) }
                    });
                    toast("已入库，凭证生成中", "success");
                    await loadDonations(pageNumber);
                });
                return;
            }
            const certButton = ordinaryClick(event, "[data-donation-cert]");
            if (certButton) {
                const id = certButton.dataset.donationCert;
                withButton(certButton, async () => {
                    await api("/api/donation/certificate/" + encodeURIComponent(id), { file: true });
                });
            }
        });

        if (applyForm) loadAvailableItems();
        loadDonations(1);
    }

    const activityPage = document.querySelector("[data-activity-root]");
    if (activityPage) {
        const role = activityPage.dataset.role || "";
        const manager = role === "admin" || role === "club";
        const student = role === "student";
        const form = document.querySelector("#activity-form");
        const formTitle = activityPage.querySelector("[data-activity-form-title]");
        const formSubmit = form?.querySelector("[data-activity-submit]");
        const cancelEdit = form?.querySelector("[data-activity-cancel-edit]");
        const campusHint = form?.querySelector("[data-activity-campus-hint]");
        const activityIdField = form?.elements.namedItem("activityId");
        const titleField = form?.elements.namedItem("title");
        const campusField = form?.elements.namedItem("campus");
        const locationField = form?.elements.namedItem("location");
        const startField = form?.elements.namedItem("startAt");
        const endField = form?.elements.namedItem("endAt");
        const quotaField = form?.elements.namedItem("quota");
        const descriptionField = form?.elements.namedItem("description");
        const listSection = activityPage.querySelector("[data-activity-list]");
        const cards = activityPage.querySelector("[data-activity-cards]");
        const listEmpty = activityPage.querySelector("[data-activity-empty]");
        const total = activityPage.querySelector("[data-activity-total]");
        const campusFilter = activityPage.querySelector("[data-activity-campus-filter]");
        const statusFilter = activityPage.querySelector("[data-activity-status-filter]");
        const detail = activityPage.querySelector("[data-activity-detail]");
        const detailTitle = activityPage.querySelector("[data-activity-detail-title]");
        const detailStatus = activityPage.querySelector("[data-activity-detail-status]");
        const detailCampus = activityPage.querySelector("[data-activity-detail-campus]");
        const detailLocation = activityPage.querySelector("[data-activity-detail-location]");
        const detailStart = activityPage.querySelector("[data-activity-detail-start]");
        const detailEnd = activityPage.querySelector("[data-activity-detail-end]");
        const detailJoined = activityPage.querySelector("[data-activity-detail-joined]");
        const detailMyJoin = activityPage.querySelector("[data-activity-detail-myjoin]");
        const detailDescription = activityPage.querySelector("[data-activity-detail-description]");
        const detailItems = activityPage.querySelector("[data-activity-detail-items]");
        const detailItemsEmpty = activityPage.querySelector("[data-activity-detail-items-empty]");
        const joinArea = activityPage.querySelector("[data-activity-join-area]");
        const joinNote = activityPage.querySelector("[data-activity-join-note]");
        const joinForm = document.querySelector("#activity-join-form");
        const joinSubmit = joinForm?.querySelector("[data-activity-join-submit]");
        const joinItem = joinForm?.elements.namedItem("itemId");
        const joinItemsHint = activityPage.querySelector("[data-activity-join-items-hint]");
        const statusLabels = { 0: "草稿", 1: "报名中", 2: "进行中", 3: "已结束", 4: "已取消" };
        const statusClasses = {
            0: "dict-status is-off", 1: "dict-status", 2: "dict-status is-doing",
            3: "dict-status is-off", 4: "dict-status is-fail"
        };
        const modeLabels = { exchange: "以物换物", consign: "低价寄售" };
        const itemStatusLabels = { 0: "待审核", 1: "在售", 2: "已锁定", 3: "已完成", 4: "已下架", 5: "审核未通过" };
        const campusLabels = new Map(Array.from(campusFilter?.options || [],
            option => [option.value, option.textContent.trim()]));
        let openDetailId = null;
        let listPage = 1;

        function stamp(value) {
            return value ? String(value).replace("T", " ") : "—";
        }

        function campusLabel(value) {
            if (!value) return "未指定";
            return campusLabels.get(String(value)) || String(value);
        }

        function statusBadge(value) {
            return node("span", statusClasses[value] || "dict-status is-off", statusLabels[value] || "未知状态");
        }

        function paintStatus(element, value) {
            element.textContent = statusLabels[value] || "未知状态";
            element.className = statusClasses[value] || "dict-status is-off";
        }

        function toServerDate(value) {
            if (!value) return "";
            const text = value.replace("T", " ");
            return text.length === 16 ? text + ":00" : text;
        }

        function toLocalInput(value) {
            return value ? String(value).replace(" ", "T").slice(0, 16) : "";
        }

        function endedAt(value) {
            if (!value) return false;
            const time = new Date(String(value).replace(" ", "T") + "+08:00").getTime();
            return Number.isFinite(time) && time <= Date.now();
        }

        function activityCard(activity) {
            const article = node("article", "panel padded activity-card");
            article.dataset.activityCard = String(activity.activityId);
            const head = node("div", "activity-card-head");
            head.append(node("h3", "", activity.title || "未命名活动"), statusBadge(activity.status));
            const facts = node("dl", "activity-facts");
            const fact = (label, value) => facts.append(node("dt", "", label), node("dd", "", value));
            fact("校区", campusLabel(activity.campus));
            fact("地点", activity.location || "未指定");
            fact("起止时间", stamp(activity.startAt) + " 至 " + stamp(activity.endAt));
            fact("报名名额", "已报名 " + (activity.joinedCount ?? 0) + " / " + (activity.quota ?? 0));
            fact("参与人数", String(activity.participantCount ?? 0));
            fact("实际成交", String(activity.completeCount ?? 0));
            const actions = node("div", "activity-card-actions");
            const viewButton = node("button", "btn btn-outline-primary btn-sm", "查看详情");
            viewButton.type = "button";
            viewButton.dataset.activityView = String(activity.activityId);
            actions.append(viewButton);
            if (student && activity.status === 1) {
                const quick = node("button", "btn btn-primary btn-sm", "报名");
                quick.type = "button";
                quick.dataset.activityJoinQuick = String(activity.activityId);
                actions.append(quick);
            }
            if (manager && [0, 1, 2].includes(activity.status)) {
                const edit = node("button", "btn btn-outline-secondary btn-sm", "编辑");
                edit.type = "button";
                edit.dataset.activityEdit = String(activity.activityId);
                const end = node("button", "btn btn-outline-danger btn-sm", "结束");
                end.type = "button";
                end.dataset.activityEnd = String(activity.activityId);
                actions.append(edit, end);
            }
            article.append(head, facts, actions);
            return article;
        }

        async function loadActivities(number = 1) {
            const query = new URLSearchParams({ page: String(number), pageSize: "6" });
            if (campusFilter.value) query.set("campus", campusFilter.value);
            if (statusFilter.value !== "") query.set("status", statusFilter.value);
            try {
                const page = await api("/api/activity/list?" + query);
                if (page.page > Math.max(1, page.pages)) return loadActivities(Math.max(1, page.pages));
                const list = page.list || [];
                listPage = page.page || number;
                cards.replaceChildren(...list.map(activityCard));
                cards.hidden = list.length === 0;
                listEmpty.hidden = list.length > 0;
                total.textContent = (page.total ?? 0) + " 个";
                pager(listSection, page, target => "#" + target);
            } catch (error) {
                showError(error);
            }
        }

        function activityItem(item) {
            const li = node("li", "activity-detail-item");
            const info = node("div", "activity-detail-item-main");
            const link = node("a", "", item.title || ("物品 #" + item.itemId));
            link.href = context + "/pages/items/" + encodeURIComponent(item.itemId);
            info.append(link);
            const parts = [];
            const price = Number(item.price);
            if (item.tradeMode === "consign" && item.price != null && Number.isFinite(price)) {
                parts.push("¥" + price.toFixed(2));
            } else if (item.tradeMode) {
                parts.push(modeLabels[item.tradeMode] || item.tradeMode);
            }
            const condition = item.conditionLabel || item.conditionLevel;
            if (condition) parts.push(condition);
            if (item.campus) parts.push(campusLabel(item.campus));
            if (item.status != null && itemStatusLabels[item.status]) parts.push(itemStatusLabels[item.status]);
            li.append(info, node("span", "item-meta", parts.join(" · ")));
            return li;
        }

        async function loadJoinItems() {
            if (!joinForm) return;
            const previous = joinItem.value;
            const placeholder = node("option", "", "不携带物品（可不选）");
            placeholder.value = "";
            joinItem.replaceChildren(placeholder);
            joinItemsHint.hidden = false;
            joinItemsHint.textContent = "正在加载我的在售物品…";
            try {
                const page = await api("/api/item/my?status=1&page=1&pageSize=100");
                const list = page.list || [];
                for (const item of list) {
                    const option = node("option", "", item.title);
                    option.value = String(item.itemId);
                    joinItem.append(option);
                }
                if (previous && list.some(item => String(item.itemId) === previous)) joinItem.value = previous;
                if (list.length === 0) joinItemsHint.textContent = "你当前没有在售物品，仍可不携带物品报名。";
                else joinItemsHint.hidden = true;
            } catch (error) {
                joinItemsHint.textContent = "我的在售物品加载失败，可不携带物品报名。";
                showError(error);
            }
        }

        function renderJoin(view) {
            joinArea.hidden = false;
            if (!student || !joinForm) return;
            joinNote.hidden = true;
            joinForm.hidden = true;
            joinItemsHint.hidden = true;
            if (view.myJoinStatus === 1) {
                joinNote.hidden = false;
                joinNote.textContent = "你已报名该活动。";
                return;
            }
            if (view.status !== 1) {
                joinNote.hidden = false;
                joinNote.textContent = "活动当前为「" + (statusLabels[view.status] || "未知状态") + "」，不可报名。";
                return;
            }
            if (endedAt(view.endAt)) {
                joinNote.hidden = false;
                joinNote.textContent = "活动报名已截止，不可报名。";
                return;
            }
            joinForm.hidden = false;
            joinSubmit.textContent = view.myJoinStatus === 0 ? "重新报名" : "报名参加";
            loadJoinItems();
        }

        function renderDetail(view) {
            detailTitle.textContent = view.title || "活动详情";
            paintStatus(detailStatus, view.status);
            detailCampus.textContent = campusLabel(view.campus);
            detailLocation.textContent = view.location || "未指定";
            detailStart.textContent = stamp(view.startAt);
            detailEnd.textContent = stamp(view.endAt);
            detailJoined.textContent = (view.joinedCount ?? 0) + " / " + (view.quota ?? 0);
            detailMyJoin.textContent = view.myJoinStatus === 1 ? "已报名" : view.myJoinStatus === 0 ? "已取消" : "未报名";
            detailDescription.textContent = view.description ? view.description : "暂无活动说明";
            const items = view.items || [];
            detailItems.replaceChildren(...items.map(activityItem));
            detailItemsEmpty.hidden = items.length > 0;
            detail.hidden = false;
            renderJoin(view);
        }

        async function openDetail(activityId, focusJoin = false) {
            try {
                const view = await api("/api/activity/detail?activityId=" + encodeURIComponent(activityId));
                openDetailId = String(view.activityId);
                renderDetail(view);
                detail.scrollIntoView({ behavior: "smooth", block: "start" });
                if (focusJoin) {
                    requestAnimationFrame(() => {
                        const target = detail.querySelector("#activity-join-form:not([hidden]) [data-activity-join-submit]");
                        (target || detail).focus({ preventScroll: true });
                    });
                }
            } catch (error) {
                showError(error);
            }
        }

        function resetForm() {
            if (!form) return;
            campusField.disabled = false;
            form.reset();
            activityIdField.value = "";
            form.classList.remove("was-validated");
            campusHint.hidden = true;
            formTitle.textContent = "发布活动";
            formSubmit.textContent = "发布活动";
            cancelEdit.hidden = true;
        }

        async function beginEdit(activityId) {
            if (!form) return;
            const view = await api("/api/activity/detail?activityId=" + encodeURIComponent(activityId));
            activityIdField.value = String(view.activityId);
            titleField.value = view.title || "";
            campusField.value = view.campus || "";
            locationField.value = view.location || "";
            startField.value = toLocalInput(view.startAt);
            endField.value = toLocalInput(view.endAt);
            quotaField.value = view.quota != null ? String(view.quota) : "";
            descriptionField.value = view.description || "";
            campusField.disabled = true;
            campusHint.hidden = false;
            form.classList.remove("was-validated");
            formTitle.textContent = "编辑活动 #" + view.activityId;
            formSubmit.textContent = "保存修改";
            cancelEdit.hidden = false;
            form.scrollIntoView({ behavior: "smooth", block: "start" });
            titleField.focus({ preventScroll: true });
        }

        function endActivity(button) {
            const id = button.dataset.activityEnd;
            const input = window.prompt("可选：填写结束活动的原因（最多 255 字）。取消不会结束活动。", "");
            if (input === null) return;
            const reason = input.trim();
            if (reason.length > 255) {
                toast("结束原因不能超过 255 字。");
                return;
            }
            if (!window.confirm("确定结束这个活动吗？结束后不可恢复。")) return;
            withButton(button, async () => {
                const body = { activityId: Number(id) };
                if (reason) body.reason = reason;
                const summary = await api("/api/activity/end", {
                    method: "POST", body, operation: "activity-end-" + id
                });
                toast("活动已结束：参与 " + (summary.participantCount ?? 0) + " 人，关联物品实际成交 "
                    + (summary.completeCount ?? 0) + " 件。", "success");
                await loadActivities(listPage);
                if (openDetailId) await openDetail(openDetailId);
            });
        }

        if (form) {
            form.addEventListener("submit", event => {
                event.preventDefault();
                if (!valid(form)) return;
                const title = titleField.value.trim();
                if (!title) {
                    toast("请填写活动标题。");
                    titleField.focus();
                    return;
                }
                const location = locationField.value.trim();
                if (!location) {
                    toast("请填写活动地点。");
                    locationField.focus();
                    return;
                }
                if (!startField.value || !endField.value) {
                    toast("请填写活动的开始时间和结束时间。");
                    (startField.value ? endField : startField).focus();
                    return;
                }
                if (startField.value >= endField.value) {
                    toast("活动结束时间必须晚于开始时间。");
                    endField.focus();
                    return;
                }
                const quota = Number(quotaField.value);
                if (!Number.isInteger(quota) || quota < 1) {
                    toast("活动名额必须是大于等于 1 的整数。");
                    quotaField.focus();
                    return;
                }
                const editingId = activityIdField.value;
                const description = descriptionField.value.trim();
                const startAt = toServerDate(startField.value);
                const endAt = toServerDate(endField.value);
                withButton(formSubmit, async () => {
                    if (editingId) {
                        await api("/api/activity/update", {
                            method: "POST", operation: "activity-update-" + editingId,
                            body: { activityId: Number(editingId), title, location, startAt, endAt, quota, description }
                        });
                        toast("活动修改已保存。", "success");
                        resetForm();
                        await loadActivities(listPage);
                        if (openDetailId) await openDetail(openDetailId);
                    } else {
                        const body = { title, campus: campusField.value, location, startAt, endAt, quota };
                        if (description) body.description = description;
                        const saved = await api("/api/activity/publish", {
                            method: "POST", body, operation: "activity-publish"
                        });
                        toast("活动已发布。", "success");
                        resetForm();
                        await loadActivities(1);
                        await openDetail(saved.activityId);
                    }
                });
            });
            cancelEdit.addEventListener("click", resetForm);
        }

        campusFilter.addEventListener("change", () => loadActivities(1));
        statusFilter.addEventListener("change", () => loadActivities(1));

        if (joinForm) {
            joinForm.addEventListener("submit", event => {
                event.preventDefault();
                if (!openDetailId) return;
                const body = { activityId: Number(openDetailId) };
                if (joinItem.value) body.itemId = Number(joinItem.value);
                withButton(joinSubmit, async () => {
                    const result = await api("/api/activity/join", {
                        method: "POST", body, operation: "activity-join"
                    });
                    toast("报名成功，剩余 " + (result?.remaining ?? 0) + " 个名额", "success");
                    await loadActivities(listPage);
                    if (openDetailId) await openDetail(openDetailId);
                });
            });
        }

        activityPage.addEventListener("click", event => {
            const pageLink = ordinaryClick(event, "[data-activity-list] [data-pager] a[data-page]");
            if (pageLink) {
                event.preventDefault();
                loadActivities(Number(pageLink.dataset.page));
                return;
            }
            const viewButton = ordinaryClick(event, "[data-activity-view]");
            if (viewButton) {
                openDetail(viewButton.dataset.activityView);
                return;
            }
            const quick = ordinaryClick(event, "[data-activity-join-quick]");
            if (quick) {
                openDetail(quick.dataset.activityJoinQuick, true);
                return;
            }
            const editButton = ordinaryClick(event, "[data-activity-edit]");
            if (editButton) {
                const id = editButton.dataset.activityEdit;
                withButton(editButton, () => beginEdit(id));
                return;
            }
            const endButton = ordinaryClick(event, "[data-activity-end]");
            if (endButton) {
                endActivity(endButton);
                return;
            }
            const close = ordinaryClick(event, "[data-activity-detail-close]");
            if (close) {
                detail.hidden = true;
                openDetailId = null;
            }
        });

        loadActivities(1);
    }
})();
