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
            toast("无权执行该操作。若页面已停留较久，请刷新后再试。");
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
            const data = await api("/api/admin/item/audit", { method: "POST", operation: "item-audit",
                body: { ids, pass, remark: text || null } });
            showResults(data);
            const query = new URLSearchParams(location.search);
            renderPage(await api("/api/admin/item/pending?" + query));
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
                node("td", "", row.campus || "—"),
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

        async function loadDemand() {
            demandAudit.setAttribute("aria-busy", "true");
            status.textContent = "正在加载待审求物…";
            try {
                const page = await api("/api/admin/demand/pending?page=1&pageSize=20");
                tbody.replaceChildren(...page.list.map(demandRow));
                table.hidden = page.list.length === 0;
                total.textContent = page.total + " 条待审";
                status.textContent = page.list.length === 0 ? "当前没有待审求物。" : "";
            } catch (error) {
                table.hidden = true;
                total.textContent = "未接入";
                status.textContent = error.code === 3002
                    ? "求物审核服务尚未接入（待成员3联调）：" + error.message
                    : "加载待审求物失败：" + error.message;
            } finally {
                demandAudit.removeAttribute("aria-busy");
            }
        }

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

    const appealRoot = document.querySelector("[data-appeal-root]");
    if (appealRoot) {
        const form = appealRoot.querySelector("[data-appeal-form]");
        form.addEventListener("submit", event => {
            event.preventDefault();
            if (!valid(form)) return;
            const appealId = Number(form.elements.appealId.value);
            const pass = form.elements.pass.value === "true";
            const result = form.elements.result.value.trim();
            const body = { appealId, pass, result: result || null };
            withButton(form.querySelector('button[type="submit"]'), async () => {
                await api("/api/admin/credit/appeal/audit", { method: "POST", body, operation: "appeal-audit" });
                toast("申诉复核已提交。", "success");
                form.reset();
            });
        });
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
                toast(saved && saved.excluded ? "成交单 #" + saved.orderId + " 已排除出参考统计。"
                    : "成交单 #" + orderId + " 已更新参考统计状态。", "success");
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

        async function loadTemplates() {
            templateAdmin.setAttribute("aria-busy", "true");
            try {
                const page = await api("/api/template/list?pageSize=100");
                const rows = page.list.map(templateRow);
                rowsBody.replaceChildren(...rows);
                templateAdmin.querySelector("[data-template-table]").hidden = rows.length === 0;
                templateAdmin.querySelector("[data-template-empty]").hidden = rows.length > 0;
                templateAdmin.querySelector("[data-template-total]").textContent = page.total + " 项";
            } catch (error) {
                showError(error);
            } finally {
                templateAdmin.removeAttribute("aria-busy");
            }
        }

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
        const tabs = profile.querySelector("[data-status-tabs]");
        let query = new URLSearchParams(location.search);
        let pending;

        function rowFor(item) {
            const row = node("tr");
            const action = node("td", "row-actions");
            const detail = node("a", "", "查看");
            detail.href = context + "/pages/items/" + encodeURIComponent(item.itemId);
            action.append(detail);
            if (item.status !== 2 && item.status !== 3) {
                const edit = node("a", "", "编辑");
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
        const charts = document.querySelector("[data-charts]");
        const empty = document.querySelector("[data-stats-empty]");
        const status = document.querySelector("[data-stats-status]");
        const trendPanel = document.querySelector("#trend-chart");
        const modePanel = document.querySelector("#mode-chart");
        let trendChart;
        let modeChart;
        let pending;

        function render(points) {
            const totals = Object.fromEntries(Object.keys(aggregation).map(key => [key, 0]));
            const daily = new Map();
            const modes = new Map();
            for (const point of points) {
                const value = Number(point.value);
                if (point.dimension === "total" && Object.hasOwn(totals, point.dimensionKey)) {
                    totals[point.dimensionKey] += value;
                    if (!daily.has(point.date)) daily.set(point.date, {});
                    daily.get(point.date)[point.dimensionKey] = value;
                }
                if (point.dimension === "mode" && Object.hasOwn(modeLabels, point.dimensionKey)) {
                    modes.set(point.dimensionKey, (modes.get(point.dimensionKey) || 0) + value);
                }
            }
            for (const [key, label] of Object.entries(totals)) {
                document.querySelector('[data-metric="' + key + '"]').textContent = daily.size ? numberFormat.format(label) : "—";
            }
            empty.hidden = daily.size > 0;
            charts.hidden = daily.size === 0;
            status.textContent = daily.size ? "已更新 " + daily.size + " 天的数据" : "暂无统计";
            if (!daily.size) return;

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
            });
            trendChart.resize();

            const distribution = Array.from(modes).filter(([, value]) => value > 0)
                .map(([key, value]) => ({ name: modeLabels[key], value }));
            modePanel.hidden = !distribution.length;
            document.querySelector("[data-no-distribution]").hidden = distribution.length > 0;
            if (!distribution.length) return;
            modeChart ??= echarts.init(modePanel);
            modeChart.setOption({
                color, animationDuration: 300, aria: { enabled: true },
                tooltip: { trigger: "item", renderMode: "richText" },
                legend: { bottom: 0 },
                series: [{ type: "pie", radius: ["44%", "72%"], center: ["50%", "45%"], label: { show: false }, data: distribution }]
            });
            modeChart.resize();
        }

        async function refreshStats() {
            pending?.abort();
            const current = new AbortController();
            pending = current;
            stats.setAttribute("aria-busy", "true");
            try {
                const points = await api("/api/admin/stats/trend?" + parameters(stats), { signal: current.signal });
                if (pending === current) render(points);
            } catch (error) {
                showError(error);
            } finally {
                if (pending === current) stats.removeAttribute("aria-busy");
            }
        }

        const responsiveCharts = new ResizeObserver(() => {
            if (!charts.hidden) trendChart?.resize();
            if (!charts.hidden && !modePanel.hidden) modeChart?.resize();
        });
        responsiveCharts.observe(trendPanel);
        responsiveCharts.observe(modePanel);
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
        const authorizedField = form.elements.namedItem("authorized");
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
        let available = [];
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

        function renderPicker(selected) {
            const checked = selected || new Set(Array.from(picker.querySelectorAll("input:checked"), box => box.value));
            picker.replaceChildren(...available.map(item => {
                const label = node("label", "departure-option");
                const box = node("input", "form-check-input");
                box.type = "checkbox";
                box.name = "itemIds";
                box.value = String(item.itemId);
                box.checked = checked.has(String(item.itemId));
                const text = node("span", "departure-option-text");
                text.append(node("strong", "", item.title));
                const price = item.tradeMode === "consign" ? "¥" + item.price : "以物换物";
                const campus = campusLabels.get(item.campus) || "";
                text.append(node("small", "departure-option-meta", campus ? price + " · " + campus : price));
                label.append(box, text);
                return label;
            }));
        }

        async function loadAvailable() {
            try {
                const page = await api("/api/item/my?status=1&page=1&pageSize=100");
                available = page.list;
                pickerEmpty.hidden = available.length > 0;
                renderPicker(null);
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
                node("td", "", entry.authorized ? "已授权" : "未授权"));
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
            renderPicker(new Set());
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
                authorizedField.checked = view.authorizedCount > 0;
                const selected = new Set(view.items.filter(entry => entry.item).map(entry => String(entry.item.itemId)));
                renderPicker(selected);
                formTitle.textContent = "编辑清单 #" + view.listId;
                resetButton.hidden = false;
                form.scrollIntoView({ behavior: "smooth", block: "start" });
                nameField.focus();
            } catch (error) {
                showError(error);
            }
        }

        form.addEventListener("submit", event => {
            event.preventDefault();
            if (!valid(form)) return;
            if (authorizedField.checked && !clubField.value) {
                toast("授权到期自动转捐时，必须先选择接收社团。");
                clubField.focus();
                return;
            }
            const itemIds = Array.from(form.querySelectorAll('input[name="itemIds"]:checked'), box => Number(box.value));
            if (itemIds.length === 0) {
                toast("至少选择一件在售物品。");
                picker.querySelector("input")?.focus();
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
                itemIds,
                authorized: authorizedField.checked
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
            const open = event.target.closest("[data-departure-open]");
            if (open) {
                event.preventDefault();
                openDetail(open.dataset.departureOpen);
                return;
            }
            const edit = event.target.closest("[data-departure-edit]");
            if (edit) {
                startEdit(edit.dataset.departureEdit);
                return;
            }
            const page = event.target.closest("[data-pager] a[data-page]");
            if (page) {
                event.preventDefault();
                loadList(Number(page.dataset.page));
            }
        });

        statusFilter.addEventListener("change", () => loadList(1));

        closeButton.addEventListener("click", () => {
            if (!detailListId) return;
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
})();
