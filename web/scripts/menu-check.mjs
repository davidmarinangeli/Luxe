// The Menu in Chromium, tapped as on a phone: `npm run build && npm run check:menu [-- out/dir]`.
// A new owner sees every drink, opens one that misses something, says "I have it", and comes back to the same page;
// the search, the kinds, the switch and the cells at the end of what is at home do what they say. In every language no cell is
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
  const cells = page.locator('.menu-cell'), sw = page.locator('.onoff');
  const on = () => sw.getAttribute('aria-checked');
  const chip = (name) => page.locator('.find-bar .chip', { hasText: new RegExp(`^${name}$`) });
  const all = await cells.count();
  check(`${size}: a new owner starts on every drink`, await on() === 'false' && all > 50, `${all} cells`);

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
  check(`${size}: back on every drink, the cell no longer dimmed`, await on() === 'false' && !(await cell.getAttribute('class')).includes('need'), await cell.getAttribute('class'));

  // By name, by what goes in it, without accents; the switch and the kinds step aside, the cross brings them back.
  const field = page.locator('.find input');
  await field.fill('cafe au');
  check(`${size}: search finds a name without its accent`, (await cells.allTextContents()).some((c) => c.startsWith('Café au lait')), await cells.count());
  await field.fill('matcha');
  check(`${size}: search finds every matcha`, await cells.count() >= 4 && await sw.count() === 0, await cells.count());
  await field.fill('zzz');
  check(`${size}: nothing found is said`, await page.getByText('No drink matches').count() === 1, await cells.count());
  await page.locator('.find button').tap();
  check(`${size}: the cross empties it`, await cells.count() === all, await cells.count());

  await chip('Espresso').tap();
  await page.locator('.big-tiles .tile').first().waitFor();
  await page.waitForTimeout(300);
  const tiles = page.locator('.big-tiles .tile');
  check(`${size}: a kind with few drinks has big tiles`, await tiles.count() === 6 && (await tiles.first().boundingBox()).height > 90, `${await tiles.count()} of ${(await tiles.first().boundingBox()).height}px`);
  const cut = await tiles.evaluateAll((els) => els.filter((e) => e.scrollHeight > e.clientHeight + 2).length);
  check(`${size}: no tile is cut`, cut === 0, cut);
  if (out) await page.screenshot({ path: `${out}/${size}_espresso.png` });

  await chip('All').tap();
  await sw.tap();
  await page.waitForTimeout(300);
  check(`${size}: only what is at home dims nothing`, await on() === 'true' && await page.locator('.menu-cell.need').count() === 0 && await cells.count() < all, await cells.count());
  const every = page.locator('.menu-cell', { hasText: 'All recipes' });
  await every.scrollIntoViewIfNeeded();
  await page.waitForTimeout(300);
  if (out) await page.screenshot({ path: `${out}/${size}_mine_end.png` });
  await every.tap();
  await page.waitForTimeout(200);
  check(`${size}: "All recipes" switches it off`, await on() === 'false', await on());
  await page.context().close();
}

for (const lang of ['en', 'it', 'de', 'cs', 'es', 'fr', 'pt', 'sv']) for (const [size, viewport] of Object.entries(sizes)) {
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
