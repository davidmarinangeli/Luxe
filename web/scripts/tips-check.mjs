// The first opening and the tips, as someone new meets them: `npm run build && npm run check:tips [-- out/dir]`.
// Three answers, the two tips of the first coffee, one tip a day after it, and the page with everything. Writes pictures when given a folder.
import { spawn } from 'node:child_process';
import { mkdirSync } from 'node:fs';
import { createRequire } from 'node:module';

const require = createRequire(import.meta.url);
let chromium;
try { ({ chromium } = require('playwright')); } catch { ({ chromium } = require(`${process.env.NODE_PATH ?? ''}/playwright`)); }
const PORT = process.env.PORT ?? '4187', out = process.argv[2], lang = process.env.LANG_TAG ?? 'en-GB', theme = process.env.THEME ?? 'dark';
if (out) mkdirSync(out, { recursive: true });
const server = spawn(process.execPath, ['node_modules/vite/bin/vite.js', 'preview', '--port', PORT, '--strictPort'], { stdio: 'pipe' });
process.on('exit', () => server.kill());
await new Promise((r) => server.stdout.on('data', (d) => String(d).includes(PORT) && r()));
const URL0 = `http://localhost:${PORT}/Luxe/`;
let bad = 0;
const ok = (c, what) => { if (!c) { bad++; console.error(`FAIL ${what}`); } else console.log(`ok   ${what}`); };
const browser = await chromium.launch({ args: ['--use-fake-device-for-media-stream', '--use-fake-ui-for-media-stream'] });

async function visitor(name, width, height, place) {
  const ctx = await browser.newContext({ viewport: { width, height }, locale: lang, colorScheme: theme, permissions: ['microphone'] });
  const page = await ctx.newPage();
  page.on('pageerror', (e) => ok(false, `${name}: ${e.message}`));
  const pic = async (n) => { if (out) { await page.waitForTimeout(450); await page.screenshot({ path: `${out}/${name}_${n}.png` }); } };
  const val = (k) => page.evaluate((k) => localStorage.getItem(k), k);
  const tip = (id) => page.waitForSelector('.tip.in', { timeout: 6000 }).then(() => page.evaluate(() => [document.querySelector('.tip').dataset.id, document.querySelector('.tip b').textContent])).then(([got, x]) => { ok(got === id, `${name}: tip ${id}: ${got}, ${x}`); return x; }, () => { ok(false, `${name}: tip ${id} never came`); return null; });
  const open = async (r) => { await page.goto('about:blank'); await page.goto(`${URL0}${r ? `#${encodeURIComponent(JSON.stringify(r))}` : ''}`); };
  const inside = async (n) => {
    await page.waitForTimeout(450); // the slide
    const over = await page.evaluate(() => { const b = document.querySelector('.box').getBoundingClientRect(); return [...document.querySelectorAll('.welcome :is(button, h1, small, li, label), .tip, .can :is(b, small)')].filter((e) => { const r = e.getBoundingClientRect(); return r.width && (r.left < -1 || r.right > b.width + 1); }).map((e) => e.textContent); });
    ok(!over.length, `${name}: ${n} fits the screen ${over.join('|')}`);
    const cut = await page.evaluate(() => [...document.querySelectorAll('.welcome :is(.machine, .place)')].filter((e) => e.scrollHeight > e.clientHeight + 1).map((e) => `${e.textContent} ${e.scrollHeight}>${e.clientHeight}`));
    ok(!cut.length, `${name}: ${n} cuts no words ${cut.join('|')}`);
  };

  await open();
  await page.waitForSelector('.wel-machines'); await inside('machine'); await pic(1);
  ok(!(await page.$('.tip')), `${name}: no tip during the questions`);
  await page.locator('.wel-machines .machine').nth(1).click();
  await page.waitForSelector('.wel-places'); await inside('place'); await pic(2);
  await page.locator('.place').nth(place === 'hand' ? 0 : 1).click();
  await page.waitForSelector('.wel-mic'); await inside('microphone'); await pic(3);
  await page.locator('.wel-mic .cta-ring').click();
  await page.waitForSelector('.wel-bars.on'); ok(true, `${name}: the bars listen`); await pic(4);
  await page.locator('.wel-mic .cta-ring').click();
  ok(await val('machine.model') === 'es601' && await val('app.place') === place, `${name}: machine and place are kept`);
  ok(await val('dock.shelf') === (place === 'dock' ? 'on' : 'off') && await val('dock.keep_on') === (place === 'dock' ? 'on' : 'off'), `${name}: the clock and the screen follow the place`);

  const first = await tip('start'); await inside('tip'); await pic(5);
  await page.locator('.steel-btn.big').click();
  ok(await val('tip.start') === '1', `${name}: touching the thing closes its tip`);
  await page.locator('.g2-foot .steel-btn').click();
  ok(await tip('grind') !== first, `${name}: the grind step has its own`); await pic(6);
  await page.locator('.tip-acts button').last().click();
  await page.waitForSelector('.tip', { state: 'detached' }); ok(await val('tip.grind') === '1', `${name}: closed for good`);

  const now = Date.now(), shot = (id) => ({ id, atMillis: now - id * 1000, drinkId: 'espresso_single', beanId: null, strengthDots: 2, grindUsed: 13, seconds: 36, mainStartS: 10, yieldMl: null, taste: null });
  await page.evaluate((s) => localStorage.setItem('shots', JSON.stringify(s)), [1, 2, 3, 4, 5, 6].map(shot));
  await open({ name: 'guide', id: 'espresso_single', shot: 1, step: 5 });
  await page.waitForSelector('.yield'); await page.waitForTimeout(200); await pic(7);
  await open();
  await tip('beans'); await inside('tip'); await pic(8);
  await page.locator('.tip-go').click();
  await page.waitForSelector('.beans-edit'); ok(await val('tip.beans') === '1' && !!(await val('tip.last')), `${name}: its button goes there`);
  await open(); await page.waitForTimeout(2500); ok(!(await page.$('.tip')), `${name}: no second one the same day`);
  await page.evaluate(() => localStorage.setItem('tip.last', '1'));
  await open(); if (height > width) await page.evaluate(() => document.querySelector('.scr').scrollTo(0, 240));
  await tip('kitchen'); await pic(9);
  await page.evaluate(() => { localStorage.setItem('tip.last', '1'); localStorage.setItem('tip.kitchen', '1'); });
  await open({ name: 'guide', id: 'espresso_single', shot: 1, step: 5 }); await tip('puck'); await pic(10);
  await open({ name: 'can' }); await page.waitForSelector('.can-row'); await inside('everything'); await pic(11);
  ok(await page.locator('.can-row').count() === 12, `${name}: twelve things`);
  ok(await page.locator('.can-used').count() >= 2, `${name}: what was used has a tick`);
  await page.evaluate(() => document.querySelector('.scr').scrollTo(0, 9999)); await pic(12);
  await open({ name: 'setup', at: 'dock' }); await page.waitForTimeout(300); await pic(13);
  await ctx.close();
}
const sizes = { phone: [393, 852, 'hand'], small: [360, 640, 'hand'], dock: [829, 393, 'dock'] };
await Promise.all(Object.entries(sizes).map(([n, [w, h, p]]) => visitor(n, w, h, p)));
await browser.close();
console.log(bad ? `${bad} failed` : 'all good');
process.exit(bad ? 1 : 0);
