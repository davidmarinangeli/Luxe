// The Menu in Chromium, tapped as on a phone: `npm run build && npm run check:menu [-- out/dir]`.
// A new owner sees every recipe, opens one that misses something, says "I have it", and comes back to the same shelf;
// the switch, the kind chips and the cells at the end of My inventory do what they say. In every language no cell is
// taller than its text allows. With a folder, a picture of the shelf in each language lands there.
import { spawn } from 'node:child_process';
import { createRequire } from 'node:module';

const require = createRequire(import.meta.url);
let chromium;
try { ({ chromium } = require('playwright')); } catch { ({ chromium } = require(`${process.env.NODE_PATH ?? ''}/playwright`)); }
const out = process.argv[2];
const server = spawn(process.execPath, ['node_modules/vite/bin/vite.js', 'preview', '--port', '4187', '--strictPort'], { stdio: 'pipe' });
process.on('exit', () => server.kill()); // a failed check must not leave the preview running
await new Promise((r) => server.stdout.on('data', (d) => String(d).includes('4187') && r()));
const browser = await chromium.launch();
let fail = 0;
const check = (what, ok, got) => { console.log(`${ok ? 'ok  ' : 'FAIL'} ${what}: ${got}`); if (!ok) fail++; };
const sizes = { phone: { width: 393, height: 852 }, dock: { width: 829, height: 393 } };
const url = `http://localhost:4187/Luxe/#${encodeURIComponent(JSON.stringify({ name: 'home', cat: 'menu' }))}`;

async function open(viewport, lang) {
  const ctx = await browser.newContext({ viewport, screen: viewport, isMobile: true, hasTouch: true, locale: 'en-GB', deviceScaleFactor: 2 });
  await ctx.addInitScript((l) => { localStorage.setItem('machine.model', 'es601'); localStorage.setItem('machine.region', 'eu'); localStorage.setItem('app.lang', l); }, lang);
  const page = await ctx.newPage();
  await page.goto(url);
  await page.locator('.menu-cell').first().waitFor();
  await page.waitForTimeout(300);
  return page;
}

for (const [size, viewport] of Object.entries(sizes)) {
  const page = await open(viewport, 'en');
  const counts = () => page.locator('.menu-switch b').allTextContents();
  const on = () => page.locator('.menu-switch .on').textContent();
  const [mine, all] = await counts();
  check(`${size}: a new owner starts on every recipe`, (await on()).startsWith('All') && Number(all) > Number(mine), `${await on()}, ${mine} in the kitchen`);
  // Every recipe and the "New drink" cell.
  check(`${size}: one cell per recipe`, await page.locator('.menu-cell').count() === Number(all) + 1, await page.locator('.menu-cell').count());

  const cell = page.locator('.menu-cell', { hasText: 'Spanish latte' });
  check(`${size}: a cell names what is missing`, (await cell.textContent()).includes('+ condensed milk'), await cell.textContent());
  await cell.tap();
  await page.locator('.missing-bar').waitFor();
  check(`${size}: the recipe says it too`, (await page.locator('.missing-bar').textContent()).includes('Needs condensed milk'), await page.locator('.missing-bar').textContent());
  await page.locator('.missing-bar button').tap();
  await page.waitForTimeout(200);
  check(`${size}: "I have it" clears the bar`, await page.locator('.missing-bar').count() === 0, await page.locator('.missing-bar').count());
  await page.goBack();
  await cell.waitFor();
  check(`${size}: back on every recipe, more in the kitchen`, (await on()).startsWith('All') && Number((await counts())[0]) > Number(mine), await counts());
  check(`${size}: the cell is no longer dimmed`, !(await cell.getAttribute('class')).includes('need'), await cell.getAttribute('class'));

  const last = page.locator('.kind-chip').last();
  await last.tap();
  await page.waitForTimeout(900);
  check(`${size}: a kind chip jumps to its group`, await page.locator('.kind-chip.on').textContent() === await last.textContent(), await page.locator('.kind-chip.on').textContent());
  if (out) await page.screenshot({ path: `${out}/${size}_jump.png` });

  await page.evaluate(() => document.querySelector('.scr').scrollTo(0, 0));
  await page.locator('.menu-switch button').first().tap();
  await page.waitForTimeout(300);
  check(`${size}: My inventory dims nothing`, await page.locator('.menu-cell.need').count() === 0, await page.locator('.menu-cell').count());
  const every = page.locator('.menu-cell', { hasText: 'All recipes' });
  await every.scrollIntoViewIfNeeded();
  await page.waitForTimeout(300);
  if (out) await page.screenshot({ path: `${out}/${size}_mine_end.png` });
  await every.tap();
  await page.waitForTimeout(200);
  check(`${size}: "All recipes" switches over`, (await on()).startsWith('All'), await on());
  await page.context().close();
}

for (const lang of ['en', 'it', 'de', 'cs', 'es', 'fr', 'pt']) for (const [size, viewport] of Object.entries(sizes)) {
  const page = await open(viewport, lang);
  const over = await page.evaluate(() => [...document.querySelectorAll('.menu-cell')]
    .filter((c) => { const t = c.querySelector('.menu-text'); return t.scrollWidth > t.clientWidth + 1 || t.offsetHeight > c.clientHeight; }).map((c) => c.textContent));
  const wide = await page.evaluate(() => document.documentElement.scrollWidth - innerWidth);
  check(`${lang} ${size}: every name and need fits`, !over.length && wide <= 0, over.length ? over.join(' | ') : 'all');
  if (out) await page.screenshot({ path: `${out}/${size}_${lang}.png` });
  await page.context().close();
}
await browser.close();
server.kill();
console.log(fail ? `${fail} failed` : 'all good');
process.exit(fail ? 1 : 0);
