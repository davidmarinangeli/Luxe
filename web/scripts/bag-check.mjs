// The bean editor's "Scan the bag" in the built app: `npm run build && npm run check:bag [-- out/dir]`.
// Chromium photographs a drawn bag (a tilted EAN-13 on brown paper), Open Food Facts is a stub. Checks the fields
// filled without a Gemini key, the barcode kept with the coffee, and the next bag of it recognised with no request.
import { spawn } from 'node:child_process';
import { mkdirSync } from 'node:fs';
import { createRequire } from 'node:module';

const require = createRequire(import.meta.url);
let chromium;
try { ({ chromium } = require('playwright')); } catch { ({ chromium } = require(`${process.env.NODE_PATH ?? ''}/playwright`)); }

const out = process.argv[2];
if (out) mkdirSync(out, { recursive: true });
const server = spawn(process.execPath, ['node_modules/vite/bin/vite.js', 'preview', '--port', '4181', '--strictPort'], { stdio: 'pipe' });
process.on('exit', () => server.kill());
await new Promise((r) => server.stdout.on('data', (d) => String(d).includes('4181') && r()));
const url = 'http://localhost:4181/Luxe/';
const EAN = '8000070025035';
const fail = (m) => { console.error(`FAIL ${m}`); process.exit(1); };
const ok = (c, m) => { if (!c) fail(m); console.log(`ok   ${m}`); };

const browser = await chromium.launch();
const ctx = await browser.newContext({ viewport: { width: 393, height: 852 }, deviceScaleFactor: 2, serviceWorkers: 'block' });
let asked = 0;
await ctx.route('https://world.openfoodfacts.org/**', (r) => {
  asked++;
  if (!r.request().url().includes(`/product/${EAN}.json`)) return r.fulfill({ status: 404, json: {} });
  return r.fulfill({ status: 200, headers: { 'access-control-allow-origin': '*' }, json: { status: 1, product: { product_name: 'Lavazza Café en grains 1000 g', brands: 'Lavazza', ingredients_text: '100% arabica', categories_tags: ['en:coffee-beans'] } } });
});
await ctx.addInitScript(() => {
  if (localStorage.getItem('machine.model')) return;
  localStorage.setItem('machine.model', 'es601'); localStorage.setItem('machine.region', 'eu'); localStorage.setItem('tip.start', '1'); localStorage.setItem('tip.grind', '1'); localStorage.setItem('app.lang', 'en');
  localStorage.setItem('beans', JSON.stringify([{ id: 1, name: 'Mokador', roastEpochDay: -1, active: true }]));
});
const page = await ctx.newPage();
page.on('pageerror', (e) => fail(e.message));
await page.goto(url);

/** A 2400 × 3000 bag with the code turned 11°, as the camera would hand it over. */
const jpeg = Buffer.from(await page.evaluate((code) => {
  const L = ['0001101', '0011001', '0010011', '0111101', '0100011', '0110001', '0101111', '0111011', '0110111', '0001011'];
  const P = ['LLLLLL', 'LLGLGG', 'LLGGLG', 'LLGGGL', 'LGLLGG', 'LGGLLG', 'LGGGLL', 'LGLGLG', 'LGLGGL', 'LGGLGL'][+code[0]];
  const inv = (s) => [...s].map((b) => (b === '1' ? '0' : '1')).join(''), rev = (s) => [...s].reverse().join('');
  const bits = `101${[...code.slice(1, 7)].map((d, i) => (P[i] === 'L' ? L[+d] : rev(inv(L[+d])))).join('')}01010${[...code.slice(7)].map((d) => inv(L[+d])).join('')}101`;
  const c = document.createElement('canvas');
  c.width = 2400; c.height = 3000;
  const x = c.getContext('2d');
  x.fillStyle = '#8C5A36'; x.fillRect(0, 0, 2400, 3000);
  x.translate(1200, 1700); x.rotate(0.2);
  x.fillStyle = '#fff'; x.fillRect(-500, -250, 1000, 500);
  x.fillStyle = '#111';
  [...bits].forEach((b, i) => { if (b === '1') x.fillRect(-380 + i * 8, -180, 8, 360); });
  return c.toDataURL('image/jpeg', 0.85).split(',')[1];
}, EAN), 'base64');

const add = async () => { await page.goto(`${url}#${encodeURIComponent(JSON.stringify({ name: 'beans', edit: 'new' }))}`); await page.reload(); await page.waitForSelector('.beans-edit'); };
const scan = () => page.setInputFiles('.beans-edit input[type=file]', { name: 'bag.jpg', mimeType: 'image/jpeg', buffer: jpeg });

await add();
await scan();
await page.waitForFunction(() => document.querySelector('.scan-status')?.textContent.includes('Open Food Facts'), null, { timeout: 15_000 });
ok(await page.inputValue('.name-input') === 'Café en grains', 'the name comes from the barcode, without brand and weight');
ok(await page.inputValue('.meta-input >> nth=0') === 'Lavazza', 'so does the roaster');
if (out) await page.screenshot({ path: `${out}/bag_code.png` });
await page.click('.edit-actions .cta-ring');
await page.waitForSelector('.machine-step'); // saved: now the machine's own steps for new beans
await page.click('.beans-edit .cta-ring:visible');
await page.waitForSelector('.bean-list');
const saved = await page.evaluate(() => Object.entries(localStorage).find(([k, v]) => k.startsWith('bean.meta.') && v.includes('"ean"'))?.[1] ?? '');
ok(saved.includes(`"ean":"${EAN}"`), 'the barcode is kept with the coffee');

const before = asked;
await add();
await scan();
await page.waitForFunction(() => document.querySelector('.beans-edit')?.textContent.includes('Recognised by its barcode'), null, { timeout: 15_000 });
ok(asked === before, 'the next bag is recognised without asking anyone');
if (out) await page.screenshot({ path: `${out}/bag_known.png` });
await browser.close();
process.exit(0);
