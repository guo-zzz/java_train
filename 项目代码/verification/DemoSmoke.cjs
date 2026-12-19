// Use an isolated local WAR initialized with demo.sql. This creates a swap group and a chat message.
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


(async()=>{
 const browser=await chromium.launch({executablePath,headless:true});
 try{
  const page=await browser.newPage();
  page.setDefaultTimeout(12000);
  const {nextToken}=await login(page,'demo_a','/pages/profile');
  const price=await result(page.request,'/api/market/price?categoryId=11&specKey='+encodeURIComponent('第二版'),0);
  assert.equal(price.sampleSize,5);
  assert.equal(+price.mean,15);
  console.log('DEMO login and price PASS');
  const write=(path,data)=>result(page.request,'/api/'+path,0,{data, headers:{'X-CSRF-Token':nextToken,'Idempotency-Key':require('node:crypto').randomUUID()}});
  const swap=await write('swap/match',{campus:'main'});
  assert(swap.groupId);
  console.log('DEMO swap PASS');
  await checkResponse(page,'/pages/items/204','[data-contact]');
  await page.locator('[data-contact]').click();
  await page.locator('#community-dialog textarea').fill('请问还在吗');
  await page.getByRole('button',{name:'发送',exact:true}).click();
  await page.locator('#community-dialog [role=log]').getByText('请问还在吗').waitFor();
  console.log('DEMO chat PASS');
 }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exitCode=1});
