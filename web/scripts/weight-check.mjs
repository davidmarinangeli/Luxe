// The cup's weight on the timer in Chromium: `npm run build && npm run check:weight [-- out/dir]`. Typed with a comma or a
// dot, nonsense falls back, going to the taste right after typing keeps it, and holding + runs up faster. About 10 s.
import { spawn } from 'node:child_process';
import { createRequire } from 'node:module';

const require = createRequire(import.meta.url);
let chromium;
try { ({ chromium } = require('playwright')); } catch { ({ chromium } = require(`${process.env.NODE_PATH ?? ''}/playwright`)); }
const out = process.argv[2];
const server = spawn(process.execPath, ['node_modules/vite/bin/vite.js', 'preview', '--port', '4193', '--strictPort'], { stdio: 'pipe' });
process.on('exit', () => server.kill());
await new Promise((r) => server.stdout.on('data', (d) => String(d).includes('4193') && r()));
const browser = await chromium.launch();
let fail = 0;
const check = (what, ok, got) => { console.log(`${ok ? 'ok  ' : 'FAIL'} ${what}: ${got}`); if (!ok) fail++; };

for (const [size, viewport, lang, theme] of [['phone', { width: 393, height: 852 }, 'it', 'dark'], ['dock', { width: 829, height: 393 }, 'en', 'light']]) {
  const it = lang === 'it';
  const ctx = await browser.newContext({ viewport, isMobile: true, hasTouch: true, locale: 'en-GB', deviceScaleFactor: out ? 2 : 1 });
  await ctx.addInitScript(([l, th]) => Object.entries({ 'machine.model': 'es601', 'machine.region': 'eu', 'app.lang': l, theme: th }).forEach(([k, v]) => localStorage.setItem(k, v)), [lang, theme]);
  const page = await ctx.newPage();
  page.on('pageerror', (e) => check('page error', false, e.message));
  await page.goto('http://localhost:4193/Luxe/#' + encodeURIComponent(JSON.stringify({ name: 'timer', id: 'espresso_single' })));
  await page.locator('.timer-left, main').first().waitFor();
  await page.getByRole('button', { name: it ? 'Avvia' : 'Start', exact: true }).click();
  await page.waitForTimeout(400);
  await page.getByRole('button', { name: 'Stop', exact: true }).click();
  await page.getByRole('button', { name: it ? /pesata/ : /weighed/i }).tap();
  const saved = () => page.evaluate(() => JSON.parse(localStorage.getItem('shots') ?? '[]').at(-1));
  const field = page.locator('.weight-field input').first();
  const type = async (s) => { await field.tap(); await page.waitForTimeout(80); await page.keyboard.type(s); await page.waitForTimeout(60); };

  await type('41,3');
  if (out) await page.screenshot({ path: `${out}/${size}_weight_${theme}.png` });
  check(`${size}: typed with a comma, saved while typing`, (await saved()).yieldMl === 41.3, (await saved()).yieldMl);
  await page.keyboard.press('Enter');
  check(`${size}: Enter closes it, in the app's own separator`, await field.inputValue() === (it ? '41,3' : '41.3'), await field.inputValue());
  await type('x');
  await page.keyboard.press('Enter');
  await page.waitForTimeout(60);
  check(`${size}: nonsense falls back`, (await saved()).yieldMl === 41.3, (await saved()).yieldMl);

  // Holding +: the second second moves more than the first.
  const box = await page.locator('.yield .rb').nth(1).boundingBox();
  const now = async () => Number((await field.inputValue()).replace(',', '.'));
  const a = await now();
  await page.mouse.move(box.x + 20, box.y + 20); await page.mouse.down();
  await page.waitForTimeout(1100); const b = await now();
  await page.waitForTimeout(1100); await page.mouse.up(); const c = await now();
  await page.waitForTimeout(400); const d = await now();
  check(`${size}: holding + speeds up and stops on release`, b > a && c - b > b - a && d - c <= 0.5, [a, b, c, d]);

  await page.locator('.link-action').tap();
  const dose = page.locator('.weight-field input').nth(1);
  await dose.tap(); await page.waitForTimeout(80); await page.keyboard.type('9.4');
  if (out) await page.screenshot({ path: `${out}/${size}_weight_dose_${theme}.png` });
  await page.locator('.timer-next button').tap(); // straight to the taste, keyboard still open
  await page.waitForTimeout(300);
  check(`${size}: dose kept when leaving at once`, (await saved()).doseG === 9.4 && (await saved()).yieldMl === d, JSON.stringify([(await saved()).doseG, (await saved()).yieldMl]));
  await ctx.close();
}
await browser.close();
process.exit(fail ? 1 : 0);
