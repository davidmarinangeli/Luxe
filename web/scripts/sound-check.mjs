// The app's sounds in Chromium: `npm run build && node scripts/sound-check.mjs`. Records which sound each moment starts
// (by its length), on the brew guide, the timer, a recipe and Settings, with sounds on and off. About 15 s.
import { spawn } from 'node:child_process';
import { createRequire } from 'node:module';

const require = createRequire(import.meta.url);
let chromium;
try { ({ chromium } = require('playwright')); } catch { ({ chromium } = require(`${process.env.NODE_PATH ?? ''}/playwright`)); }
const server = spawn(process.execPath, ['node_modules/vite/bin/vite.js', 'preview', '--port', '4187', '--strictPort'], { stdio: 'pipe' });
process.on('exit', () => server.kill());
await new Promise((r) => server.stdout.on('data', (d) => String(d).includes('4187') && r()));
let fail = 0;
const check = (what, got, want) => { const ok = String(got) === String(want); console.log(`${ok ? 'ok  ' : 'FAIL'} ${what}: ${got || 'silent'}`); if (!ok) fail++; };
const browser = await chromium.launch();

async function open(route, sounds) {
  const page = await browser.newPage({ viewport: { width: 829, height: 393 }, locale: 'en-GB' });
  page.on('pageerror', (e) => { console.log('FAIL page error', e.message); fail++; });
  await page.addInitScript((on) => {
    Object.entries({ 'machine.model': 'es601', 'machine.region': 'eu', 'app.lang': 'en', 'sound.on': on }).forEach(([k, v]) => localStorage.setItem(k, v));
    window.played = [];
    const start = AudioBufferSourceNode.prototype.start;
    AudioBufferSourceNode.prototype.start = function (...a) { window.played.push(this.buffer.duration); return start.apply(this, a); };
  }, sounds);
  await page.goto('http://localhost:4187/Luxe/#' + encodeURIComponent(JSON.stringify(route)));
  await page.mouse.click(2, 2); // the first tap opens the sound
  await page.waitForTimeout(700);
  return page;
}
/** Names by length: every sound's is different. */
const NAMES = { dial: 0.28, step: 1.69, shot_start: 2.41, shot_end: 2.57, ready: 2.76 };
const played = async (page) => {
  await page.waitForTimeout(150);
  const s = await page.evaluate(() => window.played.splice(0));
  return s.map((d) => Object.entries(NAMES).sort((a, b) => Math.abs(a[1] - d) - Math.abs(b[1] - d))[0][0]).join(' ');
};

for (const on of ['on', 'off']) {
  const want = (s) => (on === 'on' ? s : '');
  let p = await open({ name: 'brew', id: 'espresso_single', step: 1 }, on);
  const b = await p.locator('.dial-wrap').boundingBox();
  const cx = b.x + b.width / 2, cy = b.y + b.height / 2;
  await p.mouse.move(cx, cy - 60); await p.mouse.down();
  await p.mouse.move(cx + 60 * Math.sin(0.26), cy - 60 * Math.cos(0.26)); await p.mouse.up();
  check(`${on}: one click of the crown`, await played(p), want('dial'));
  p = await open({ name: 'timer', id: 'espresso_single' }, on);
  await p.getByText('Start', { exact: true }).click();
  check(`${on}: shot starts`, await played(p), want('shot_start'));
  await p.getByText('Stop', { exact: true }).click();
  check(`${on}: shot ends`, await played(p), want('shot_end'));
  p = await open({ name: 'recipe', id: 'recipe_latte', step: 1 }, on);
  for (let i = 0; i < 12 && await p.locator('.recipe').count(); i++) await p.locator('.rsteps .cta-ring').click();
  check(`${on}: recipe done`, await played(p), want('ready'));
}
await browser.close();
server.kill();
console.log(fail ? `${fail} failed` : 'all good');
process.exit(fail ? 1 : 0);
