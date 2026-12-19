// Run against a disposable WAR instance with the fixtures described in ui-fixtures.sql.
const assert = require("node:assert/strict");
const { mkdir } = require("node:fs/promises");
const { join } = require("node:path");
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || "playwright");

const base = process.env.CAMPUS_UI_QA_URL;
const password = process.env.CAMPUS_UI_QA_PASSWORD;
const output = process.env.CAMPUS_UI_QA_OUTPUT;
const browserName = process.env.CAMPUS_UI_QA_BROWSER;
const executablePath = process.env.CAMPUS_UI_QA_BROWSER_EXE;
assert(base && password && output && browserName && executablePath, "Missing browser QA environment variables");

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

async function geometry(page, selector) {
    const boxes = await page.locator(selector).evaluateAll(elements => elements
        .filter(element => element.getClientRects().length)
        .map(element => {
            const rect = element.getBoundingClientRect();
            return [rect.x, rect.y, rect.right, rect.bottom];
        }));
    assert(boxes.length > 1, selector);
    const viewport = await page.evaluate(() => [innerWidth, document.documentElement.scrollWidth]);
    assert(viewport[1] <= viewport[0] + 1, "Document has horizontal overflow");
    for (const box of boxes) assert(box[0] >= -1 && box[2] <= viewport[0] + 1, JSON.stringify(box));
    for (let i = 0; i < boxes.length; i++) {
        for (const after of boxes.slice(i + 1)) {
            const before = boxes[i];
            const horizontal = Math.min(before[2], after[2]) - Math.max(before[0], after[0]);
            const vertical = Math.min(before[3], after[3]) - Math.max(before[1], after[1]);
            assert(horizontal < 2 || vertical < 2, "Overlapping components for " + selector);
        }
    }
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

async function run() {
    await mkdir(output, { recursive: true });
    const browser = await chromium.launch({ executablePath, headless: true });
    const unexpected = [];
    const monitor = page => {
        page.on("pageerror", error => unexpected.push(error.message));
        page.on("response", response => {
            if (response.url().startsWith(base) && response.status() >= 400) {
                unexpected.push(response.status() + " " + response.url());
            }
        });
        page.setDefaultTimeout(20000);
    };

    try {
        const publicPage = await browser.newPage({ viewport: { width: 1440, height: 900 } });
        monitor(publicPage);
        const guestCookie = await publicPage.context().cookies();
        assert.equal(guestCookie.length, 0);
        await checkResponse(publicPage, "/", ".home-hero");
        await publicPage.evaluate(() => document.fonts.ready);
        assert.match(await publicPage.locator(".brand").textContent(), /校园循环/);
        assert.match(await publicPage.locator(".secondary-nav").textContent(), /匿名会话/);
        assert.match(await publicPage.locator(".site-footer").textContent(), /浏览闲置物品/);
        await geometry(publicPage, ".brand, .primary-links > a, .nav-actions > a");
        await publicPage.screenshot({ path: join(output, browserName + "-home.png"), fullPage: true });
        const css = await publicPage.request.get(base + "/css/app.css");
        assert.match(css.headers()["content-type"], /^text\/css/);
        assert(await publicPage.evaluate(() => typeof bootstrap.Toast === "function"));

        await result(publicPage.request, "/api/item/search?keyword=" + encodeURIComponent("教材"), 0);
        await result(publicPage.request, "/api/notify/list", 1002);
        await result(publicPage.request, "/api/admin/stats/export", 1002);
        await result(publicPage.request, "/api/login", 1003, { data: { username: "ui_student", password } });
        await checkResponse(publicPage, "/pages/profile", '[data-access-code="1002"] a');
        await checkResponse(publicPage, "/pages/modules/demand", "#community-list p");
        await checkResponse(publicPage, "/pages/modules/activity", "[data-activity-root]");

        const ssr = await browser.newPage({ javaScriptEnabled: false });
        await checkResponse(ssr, "/pages/items?categoryId=1&pageSize=1&page=2", ".item-card h3");
        assert.equal(await ssr.locator(".item-card h3").textContent(), "教材 <b>安全渲染</b>");
        assert.equal(await ssr.locator(".item-card h3 b").count(), 0);
        assert.match(await ssr.locator("[data-pager]").textContent(), /2\s*\/\s*2/);
        await checkResponse(ssr, "/pages/items/701", ".detail-gallery img");
        assert.equal(await ssr.locator(".preserve-lines").textContent(), "<img src=bad>");
        const cover = await ssr.request.get(base + "/pages/media/items/701/0");
        assert.equal(cover.status(), 200);
        assert.equal(cover.headers()["content-type"], "image/jpeg");
        await ssr.close();

        await checkResponse(publicPage, "/pages/items?pageSize=1", ".item-card h3");
        await publicPage.evaluate(() => { window.catalogMarker = "same document"; });
        await publicPage.locator('a[data-page="2"]').click();
        await publicPage.waitForFunction(() => document.querySelector(".item-card h3").textContent.includes("安全渲染"));
        assert.equal(await publicPage.evaluate(() => window.catalogMarker), "same document");
        assert.equal(await publicPage.locator(".item-card h3 b").count(), 0);
        await publicPage.locator("#keyword").fill("无此验收物品");
        await publicPage.locator("#catalog-form button").click();
        await publicPage.locator("[data-catalog-empty]").waitFor();
        assert.equal(await publicPage.locator(".item-card").count(), 0);
        await publicPage.goBack();
        await publicPage.locator(".item-card").waitFor();
        assert.equal(await publicPage.evaluate(() => window.catalogMarker), "same document");

        const student = await browser.newPage({ viewport: { width: 1440, height: 900 } });
        monitor(student);
        const tokens = await login(student, "ui_student", "/pages/profile");
        await student.locator(".profile-card .verification").waitFor();
        assert.equal(await student.locator(".dropdown-item[href$='/dashboard']").count(), 0);
        await result(student.request, "/api/admin/stats/trend?from=2026-01-01&to=2026-01-02", 1003);
        await result(student.request, "/api/notify/readAll", 1003, { data: {} });
        await result(student.request, "/api/notify/readAll", 1003, {
            headers: { "X-CSRF-Token": tokens.guestToken, "Idempotency-Key": "smoke-stale-token" }, data: {}
        });
        await checkResponse(student, "/pages/modules/skill", "#community-list p");
        await student.getByRole("button", {name:"发布技能"}).click();
        await student.locator("#community-dialog [name=name]").fill("钢琴陪练");
        await student.getByRole("button", {name:"保存技能"}).click();
        await student.locator("#community-list").getByText("钢琴陪练").first().waitFor();
        await student.screenshot({ path: join(output, browserName + "-skill.png"), fullPage: true });
        await checkResponse(student, "/pages/modules/demand", "#community-list p");
        await student.getByRole("button", {name:"发布求物"}).click();
        const demand = student.locator("#community-dialog");
        await demand.locator("[name=title]").fill("求购高等数学");
        await demand.locator("[name=specKey]").fill("第七版");
        await demand.locator("[name=deadline]").fill(new Date(Date.now()+86400000*5).toISOString().slice(0,16));
        await demand.getByRole("button", {name:"提交审核"}).click();
        await student.locator("#community-list").getByText("求购高等数学").first().waitFor();
        await checkResponse(student, "/pages/modules/chat", "#community-list p");
        assert.doesNotMatch(await student.locator("body").innerText(), /QA-private|ui_student|QA601/);
        await checkResponse(student, "/pages/messages", "td .notification-content");
        assert.equal(await student.locator("td .notification-content img").count(), 0);
        const writeRequest = student.waitForRequest(req => req.url().endsWith("/api/notify/readAll"));
        await student.locator("[data-read-all]").click();
        const writeHeaders = (await writeRequest).headers();
        assert.equal(writeHeaders["x-csrf-token"], tokens.nextToken);
        assert.match(writeHeaders["idempotency-key"], /^[a-f0-9]{32}$/);
        await student.waitForFunction(() => document.querySelector("[data-message-rows]").textContent.includes("已读"));

        await checkResponse(student, "/pages/publish", "#publish-form");
        await student.locator("#publish-form button").click();
        await student.locator(".toast.show").waitFor();
        assert(await student.locator("#publish-form").evaluate(form => !form.checkValidity()));
        await geometry(student, "#publish-form, .publish-help");
        await student.screenshot({ path: join(output, browserName + "-publish.png"), fullPage: true });

        await student.locator("#title").fill("浏览器发帖验收 " + browserName);
        await student.locator("#categoryId").selectOption("11");
        await student.locator("#specKey").fill("习题版");
        await student.locator("#conditionLevel").selectOption("like90");
        await student.locator("#campus").selectOption("main");
        await student.locator("#expectItem").fill("高等数学");
        await student.locator("#images").setInputFiles("src/main/resources/static/media/books.jpg");
        await student.locator(".image-preview img").waitFor();
        const publishRequest = student.waitForRequest(req => req.url().endsWith("/api/item/publish"));
        await student.locator("#publish-form button").click();
        const publishHeaders = (await publishRequest).headers();
        assert.match(publishHeaders["content-type"], /^multipart\/form-data/);
        assert.match(publishHeaders["idempotency-key"], /^[a-f0-9]{32}$/);
        await student.waitForURL(base + "/pages/profile");
        await student.locator("[data-profile-rows]").getByText("浏览器发帖验收 " + browserName).first().waitFor();
        await checkResponse(student, "/pages/profile?pageSize=1", "[data-profile-rows] tr");
        const beforePage = await student.locator("[data-profile-rows]").textContent();
        await student.locator('a[data-page="2"]').click();
        await student.waitForFunction(previous => document.querySelector("[data-profile-rows]").textContent !== previous, beforePage);
        assert.equal(new URL(student.url()).searchParams.get("pageSize"), "1");

        const club = await browser.newPage({ viewport: { width: 1024, height: 768 } });
        monitor(club);
        await login(club, "ui_club", "/pages/ledger");
        assert.match(await club.locator(".management-sidebar").textContent(), /社团工作台/);
        assert.equal(await club.locator(".dropdown-item[href$='/ledger']").count(), 1);

        const admin = await browser.newPage({ viewport: { width: 1440, height: 900 }, acceptDownloads: true });
        monitor(admin);
        await login(admin, "ui_admin", "/pages/dashboard");
        await admin.locator("#trend-chart canvas").first().waitFor();
        assert.match(await admin.locator(".management-sidebar").textContent(), /管理工作台/);
        await admin.locator("#mode-chart canvas").first().waitFor();
        assert.equal(await admin.locator('[data-metric="publish"]').textContent(), "7");
        assert.equal(await admin.locator(".dropdown-item[href$='/dashboard']").count(), 1);
        await geometry(admin, ".management-sidebar, .metric");
        await admin.screenshot({ path: join(output, browserName + "-dashboard.png"), fullPage: true });
        await admin.locator("#campus").selectOption("main");
        await admin.locator("#stats-form button[type='submit']").click();
        await admin.waitForFunction(() => document.querySelector('[data-metric="publish"]').textContent === "5");
        const fileEvent = admin.waitForEvent("download");
        await admin.locator("[data-export]").click();
        const file = await fileEvent;
        assert.match(file.suggestedFilename(), /\.xlsx$/);
        assert.equal(await file.failure(), null);
        const response = await admin.request.get(base + "/api/admin/stats/export");
        assert.match(response.headers()["content-type"], /^application\/json/);
        assert.equal((await response.json()).code, 1001);

        await publicPage.setViewportSize({ width: 390, height: 844 });
        await checkResponse(publicPage, "/", ".home-hero");
        await geometry(publicPage, ".brand, .navbar-toggler, .secondary-nav a, .home-hero");
        await publicPage.locator(".navbar-toggler").click();
        await publicPage.locator("#primary-nav.show").waitFor();
        await geometry(publicPage, ".brand, .navbar-toggler, .primary-links > a, .nav-actions > a, .secondary-nav a, .home-hero");
        await publicPage.screenshot({ path: join(output, browserName + "-mobile.png"), fullPage: true });

        await admin.setViewportSize({ width: 390, height: 844 });
        await geometry(admin, ".management-sidebar, .metric");
        await admin.screenshot({ path: join(output, browserName + "-dashboard-mobile.png"), fullPage: true });

        assert.deepEqual(unexpected, []);
        console.log(browserName + " " + browser.version() + " PASS — SSR, AJAX, assets, roles, CSRF, XLSX, desktop/mobile");
    } finally {
        await browser.close();
    }
}

run().catch(error => {
    console.error(error);
    process.exitCode = 1;
});
