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

    const logout = document.querySelector("[data-logout]");
    logout?.addEventListener("click", () => withButton(logout, async () => {
        await api("/api/logout", { method: "POST" });
        location.assign(context + "/");
    }));

    const publish = document.querySelector("#publish-form");
    if (publish) {
        const mode = publish.elements.tradeMode;
        const images = publish.elements.images;
        const preview = publish.querySelector("[data-image-preview]");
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
        function checkImages() {
            const selected = Array.from(images.files);
            const bad = selected.length > 5 || selected.some(item => item.size > 2 * 1024 * 1024
                || !["image/jpeg", "image/png", "image/webp"].includes(item.type));
            images.setCustomValidity(bad ? "请选择合规的图片。" : "");
            return bad ? [] : selected;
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
        publish.addEventListener("input", () => retryKeys.delete("publish"));
        publish.addEventListener("change", () => retryKeys.delete("publish"));
        publish.addEventListener("submit", event => {
            event.preventDefault();
            checkImages();
            if (!valid(publish)) return;
            const body = new FormData(publish);
            withButton(publish.querySelector('button[type="submit"]'), async () => {
                await api("/api/item/publish", { method: "POST", body, operation: "publish" });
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
        let pending;
        profile.addEventListener("click", async event => {
            const link = ordinaryClick(event, "a[data-page]");
            if (!link) return;
            event.preventDefault();
            pending?.abort();
            const current = new AbortController();
            pending = current;
            const query = new URL(link.href).searchParams;
            profile.setAttribute("aria-busy", "true");
            try {
                const page = await api("/api/item/my?" + query, { signal: current.signal });
                if (pending !== current) return;
                const rows = page.list.map(item => {
                    const row = node("tr");
                    const action = node("td");
                    const detail = node("a", "", "查看");
                    detail.href = context + "/pages/items/" + encodeURIComponent(item.itemId);
                    action.append(detail);
                    const mode = item.tradeMode === "consign" ? "低价寄售" : "以物换物";
                    row.append(node("td", "", item.title), node("td", "", mode),
                        node("td", "", itemStatuses[item.status]), action);
                    return row;
                });
                profile.querySelector("[data-profile-rows]").replaceChildren(...rows);
                profile.querySelector("[data-profile-table]").hidden = rows.length === 0;
                profile.querySelector("[data-profile-empty]").hidden = rows.length > 0;
                profile.querySelector("[data-total]").textContent = page.total + " 件";
                pager(profile, page, target => {
                    query.set("page", target);
                    return context + "/pages/profile?" + query;
                });
            } catch (error) {
                showError(error);
            } finally {
                if (current === pending) profile.removeAttribute("aria-busy");
            }
        });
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
})();
