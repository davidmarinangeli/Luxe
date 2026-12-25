// The brew guide's photos and clips in Chromium: `npm run build && node scripts/guide-check.mjs`.
// Checks that each ES601 step shows its 3D picture, an ES701 Ninja's photo of itself from Ninja's own server, and that "Show step clip" opens the step's segment
// of the official video (the player itself is not loaded: YouTube is answered by a stub, so this runs offline too).
import { spawn } from 'node:child_process';
import { createRequire } from 'node:module';

const require = createRequire(import.meta.url);
let chromium;
try { ({ chromium } = require('playwright')); } catch { ({ chromium } = require(`${process.env.NODE_PATH ?? ''}/playwright`)); }
const server = spawn(process.execPath, ['node_modules/vite/bin/vite.js', 'preview', '--port', '4182', '--strictPort'], { stdio: 'pipe' });
process.on('exit', () => server.kill()); // a failed check must not leave the preview running
await new Promise((r) => server.stdout.on('data', (d) => String(d).includes('4182') && r()));
const browser = await chromium.launch();
const ctx = await browser.newContext({ viewport: { width: 829, height: 393 }, locale: 'en-GB' });
await ctx.addInitScript(() => { localStorage.setItem('machine.model', 'es601'); localStorage.setItem('machine.region', 'eu'); localStorage.setItem('app.lang', 'en'); });
await ctx.route('https://www.youtube-nocookie.com/**', (r) => r.fulfill({ status: 200, contentType: 'text/html', body: '<body style="background:#000"></body>' }));
await ctx.route('https://assets.sharkninja.com/**', (r) => r.fulfill({ status: 200, contentType: 'image/svg+xml', body: '<svg xmlns="http://www.w3.org/2000/svg" width="1600" height="1600"><rect width="1600" height="1600" fill="#777"/></svg>' }));
let fail = 0;
const check = (what, ok, got) => { console.log(`${ok ? 'ok  ' : 'FAIL'} ${what}: ${got}`); if (!ok) fail++; };
const expect = { 1: ['143', '151'], 2: ['153', '161'], 3: ['180', '188'], 4: ['199', '204'], 5: ['212', '217'], 6: ['218', '222'] };
let page;
for (const [n, [from, to]] of Object.entries(expect)) {
  page = await ctx.newPage();
  await page.goto(`http://localhost:4182/Luxe/#${encodeURIComponent(JSON.stringify({ name: 'guide', id: 'espresso_single', step: Number(n) - 1 }))}`);
  await page.waitForTimeout(300);
  const pic = page.locator('.g2-pic').locator('video, img').first();
  const src = await pic.getAttribute('src');
  check(`step ${n} picture`, src.includes('/art/') && (await page.request.get(new URL(src, page.url()).href)).ok(), src);
  await page.getByText('Show step clip').click();
  const frame = await page.locator('.clip-over iframe').getAttribute('src');
  check(`step ${n} clip`, frame.startsWith('https://www.youtube-nocookie.com/embed/DIwZvdYx9jo?') && frame.includes(`start=${from}&end=${to}`) && frame.includes('mute=1'), frame.split('?')[1].slice(0, 30));
  // A tap on the video itself (YouTube's Skip ad) must not close it; only the close button or a tap outside does.
  await page.locator('.clip-box').click({ position: { x: 20, y: 20 } });
  check(`step ${n} tap on clip keeps it`, (await page.locator('.clip-over').count()) === 1, 'still open');
  await page.locator('.clip-close').click();
  check(`step ${n} clip closes`, (await page.locator('.clip-over').count()) === 0, 'close button');
  await page.close();
}
// Walk the steps of an ES701 in one page, as a person does: steps 3 and 4 share a photo, which is then already cached and
// used to stay hidden (David, 2026-12-16).
await ctx.addInitScript(() => localStorage.setItem('machine.model', 'es701'));
page = await ctx.newPage();
await page.goto(`http://localhost:4182/Luxe/#${encodeURIComponent(JSON.stringify({ name: 'guide', id: 'espresso_single', step: 0 }))}`);
for (const n of [1, 2, 3, 4, 5, 6]) {
  await page.waitForTimeout(500);
  const photo = page.locator('.g2-photo');
  if (await photo.count()) {
    const src = await photo.locator('img').getAttribute('src');
    const shown = await photo.locator('.gp-layer').evaluate((el) => getComputedStyle(el).visibility !== 'hidden').catch(() => false);
    check(`ES701 step ${n}: its own photo`, shown && src.startsWith('https://assets.sharkninja.com/') && src.includes('ES701'), src);
  } else check(`ES701 step ${n}: a picture`, await page.locator('.g2-pic').count() === 1, await page.locator('.g2-pic').getAttribute('class'));
  if (n === 4) check('ES701 lock: no clip of another machine', (await page.getByText('Show step clip').count()) === 0, 'none');
  if (n < 6) await page.locator('.g2-foot .steel-btn').click();
}
await browser.close();
server.kill();
process.exit(fail ? 1 : 0);
