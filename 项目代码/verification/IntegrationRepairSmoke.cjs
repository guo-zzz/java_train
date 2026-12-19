// Use only on a fresh isolated demo.sql database. Changes favorites, chat, a listing and a donation.
const assert = require("node:assert/strict");
const {chromium} = require(process.env.PLAYWRIGHT_MODULE || "playwright");
const {CAMPUS_UI_QA_URL: base, CAMPUS_UI_QA_PASSWORD: password,
    CAMPUS_UI_QA_BROWSER_EXE: executablePath} = process.env;
assert(/^http:\/\/127[.]0[.]0[.]1:\d+$/.test(base) && password && executablePath);

(async () => {
    const browser = await chromium.launch({executablePath, headless: true});
    const errors = [];
    async function login(name, next) {
        const page = await browser.newPage();
        page.setDefaultTimeout(9000);
        page.on("pageerror", e => errors.push(e.message));
        page.on("response", r => { if (r.status() >= 500) errors.push(r.url()); });
        await page.goto(base + "/pages/login?" + new URLSearchParams({next}));
        await page.fill("#username", name);
        await page.fill("#password", password);
        await page.click("#login-form button");
        await page.waitForURL(base + next);
        return page;
    }
    try {
        const page = await login("demo_a", "/pages/profile");
        const button = name => page.getByRole("button", {name, exact: true});
        await page.goto(base + "/pages/items/204");
        await page.locator(".detail-panel .badge").getByText("在售").waitFor();
        await button("收藏").click();
        await button("取消收藏").waitFor();
        await page.goto(base + "/pages/profile");
        await page.getByRole("link", {name: "我的收藏"}).click();
        await page.locator('#favorites a[href$="/204"]').waitFor();
        await page.locator("#favorites button").click();
        await page.locator("#favorites").getByText(/还没有收藏/).waitFor();
        console.log("PASS favorites");
        await page.goto(base + "/");
        const hot = page.waitForResponse(r => r.url().includes("/api/item/hot?campus=south"));
        await page.selectOption("#hot-campus", "south");
        assert.equal((await (await hot).json()).code, 0);
        await page.goto(base + "/pages/items/204");
        await page.click("[data-contact]");
        await button("屏蔽").waitFor();
        assert.equal(await button("解除屏蔽").count(), 0);
        await button("屏蔽").click();
        await page.locator("#community-dialog").waitFor({state:"hidden"});
        await page.goto(base + "/pages/modules/chat");
        await button("查看会话").first().click();
        await button("解除屏蔽").waitFor();
        assert.equal(await button("屏蔽").count(), 0);
        await button("解除屏蔽").click();
        await page.locator("#community-dialog").waitFor({state:"hidden"});
        console.log("PASS hot campus and chat block");
        for (const account of ["demo_admin", "demo_club"]) {
            const other = await login(account, account === "demo_admin" ? "/pages/dashboard" : "/pages/ledger");
            await other.goto(base + "/pages/publish");
            await other.locator('[data-access-code="1003"]').waitFor();
            assert.equal(await other.locator(".nav-publish").count(), 0);
            if (account === "demo_admin") {
                await other.goto(base + "/pages/admin/audit");
                await other.locator("[data-demand-rows]").getByText("校本部").first().waitFor();
            }
        }
        console.log("PASS role guards and demand campus");
        const seller = await login("demo_b", "/pages/profile");
        seller.on("dialog", d => d.accept());
        await seller.click('[data-off-shelf="204"]');
        await seller.locator('a[href$="/204/edit"]').getByText("编辑并重新提交审核").waitFor();
        await seller.goto(base + "/pages/items/204");
        await seller.locator(".detail-panel .badge").getByText("已下架").waitFor();
        await seller.goto(base + "/pages/items/204/edit");
        await seller.setInputFiles("#images", "src/main/resources/static/media/books.jpg");
        const resubmitted = seller.waitForResponse(r => r.url().endsWith("/api/item/update"));
        await seller.click('#publish-form button[type="submit"]');
        // The successful submit immediately navigates away. Verify the persisted state after navigation.
        assert.equal((await resubmitted).status(), 200);
        await seller.waitForURL(base + "/pages/profile");
        await seller.locator('tr:has(a[href$="/204/edit"])').getByText("待审核").waitFor();
        await seller.goto(base + "/pages/items/204");
        await seller.locator(".detail-panel .badge").getByText("待审核").waitFor();
        console.log("PASS off-shelf, resubmit and pending status");
        await page.goto(base + "/pages/donation");
        await page.selectOption("#donation-item", "201");
        await page.selectOption("#donation-club", "1");
        const donated = page.waitForResponse(r => r.url().endsWith("/api/donation/apply"));
        await page.click("[data-donation-submit]");
        assert.equal((await (await donated).json()).code, 0);
        assert.deepEqual(errors, []);
        console.log("PASS donation and browser error checks");
    } finally {
        await browser.close();
    }
})().catch(e => { console.error(e); process.exitCode = 1; });
