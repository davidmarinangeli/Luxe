// The web timer's pump ear, end to end in a real Chromium: `npm run build && node scripts/ear-check.mjs [out/dir]`.
// Writes a 48 kHz recording of a shot (room noise and a voice-like tone, a 1.3 s pump pulse at 3 s, the pre-infusion
// pause, an 18 s main run from 13.3 s), feeds it to the browser as its microphone, opens the timer and lets the ear
// time the shot on its own. Checks the saved shot (total ≈ 28.3 s, extraction start ≈ 10.3 s) and takes screenshots
// while listening, in the pre-infusion, in the main run and when done. Beside it, a cold-pressed double (issue #46): bursts
// and silences as on its recording, 45 s of quiet before the last one; and an iPhone, whose browser forgets that the mic was allowed. Takes about a minute and a half (it runs in real time).
import { spawn } from 'node:child_process';
import { mkdirSync, writeFileSync } from 'node:fs';
import { createRequire } from 'node:module';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

const require = createRequire(import.meta.url);
let chromium;
try { ({ chromium } = require('playwright')); } catch { ({ chromium } = require(`${process.env.NODE_PATH ?? ''}/playwright`)); }
const out = process.argv[2] ?? 'shots/ear';
mkdirSync(out, { recursive: true });

// The recordings.
const SR = 48_000, mains = 50;
const recording = (name, segs) => {
const n = Math.round(segs.reduce((a, [, d]) => a + d, 0) * SR);
const pcm = Buffer.alloc(44 + n * 2);
let seed = 7, i = 0;
const rnd = () => { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed / 0x7fffffff * 2 - 1; };
for (const [kind, d] of segs) for (let k = 0, m = Math.round(d * SR); k < m; k++, i++) {
  const t = i / SR;
  let v = 0.02 * rnd() + 0.02 * Math.sin(2 * Math.PI * 220 * t) * (0.5 + 0.5 * Math.sin(2 * Math.PI * 3 * t));
  if (kind === 'pump') v += 0.25 * (Math.sin(2 * Math.PI * mains * t) + 0.3 * Math.sin(2 * Math.PI * 2 * mains * t));
  // The pump through a phone that cuts the bass: its overtones from 200 Hz up.
  if (kind === 'thin') for (let h = 4; h <= 12; h++) v += 0.012 * Math.sin(2 * Math.PI * h * mains * t);
  pcm.writeInt16LE(Math.round(Math.max(-1, Math.min(1, v)) * 32767), 44 + i * 2);
}
pcm.write('RIFF', 0); pcm.writeUInt32LE(36 + n * 2, 4); pcm.write('WAVEfmt ', 8); pcm.writeUInt32LE(16, 16);
pcm.writeUInt16LE(1, 20); pcm.writeUInt16LE(1, 22); pcm.writeUInt32LE(SR, 24); pcm.writeUInt32LE(SR * 2, 28);
pcm.writeUInt16LE(2, 32); pcm.writeUInt16LE(16, 34); pcm.write('data', 36); pcm.writeUInt32LE(n * 2, 40);
const wav = join(tmpdir(), `luxe-ear-check-${name}.wav`);
writeFileSync(wav, pcm);
return wav;
};
const wav = recording('espresso', [['room', 3.0], ['pump', 1.3], ['room', 9.0], ['pump', 18.0], ['room', 6.0]]);
const coldWav = recording('cold', [['room', 3.0], ['pump', 5.4], ['room', 14.6], ['pump', 4.0], ['room', 45.0], ['pump', 6.0], ['room', 40.0]]);

// A noise the ear takes for a pulse, 4 s before the real one.
const noiseWav = recording('noise', [['room', 3.0], ['pump', 0.6], ['room', 3.4], ['pump', 1.3], ['room', 9.0], ['pump', 18.0], ['room', 6.0]]);

// An iPhone's shot: the pump is heard only from the soak on, and without its bass.
const phoneWav = recording('phone', [['room', 7.0], ['thin', 9.0], ['room', 40.0]]);

const server = spawn(process.execPath, ['node_modules/vite/bin/vite.js', 'preview', '--port', '4179', '--strictPort'], { stdio: 'pipe' });
process.on('exit', () => server.kill()); // a failed check must not leave the preview running
await new Promise((r) => server.stdout.on('data', (d) => String(d).includes('4179') && r()));
const url = 'http://localhost:4179/Luxe/';
const launch = (file) => chromium.launch({
  args: ['--use-fake-ui-for-media-stream', '--use-fake-device-for-media-stream', `--use-file-for-fake-audio-capture=${file}%noloop`, '--autoplay-policy=no-user-gesture-required'],
});
const browser = await launch(wav);
const ctx = await browser.newContext({ viewport: { width: 829, height: 393 }, deviceScaleFactor: 2, locale: 'en-GB', colorScheme: 'dark' });
await ctx.grantPermissions(['microphone'], { origin: 'http://localhost:4179' });
await ctx.addInitScript(() => {
  if (sessionStorage.getItem('seeded')) return;
  localStorage.clear();
  Object.entries({ 'machine.model': 'es601', 'machine.region': 'eu', 'tip.start': '1', 'tip.grind': '1', 'app.lang': 'en' }).forEach(([k, v]) => localStorage.setItem(k, v));
  sessionStorage.setItem('seeded', '1');
});
let fail = 0;
const check = (what, ok, got) => { console.log(`${ok ? 'ok  ' : 'FAIL'} ${what}: ${got}`); if (!ok) fail++; };

/** Cold-pressed: the first burst is over five seconds long and must not end the shot, nor may the long silence. The three minutes before silence counts are cut by 100 s here. */
async function cold() {
  const b = await launch(coldWav);
  const c = await b.newContext({ viewport: { width: 829, height: 393 }, locale: 'en-GB', colorScheme: 'dark' });
  await c.grantPermissions(['microphone'], { origin: 'http://localhost:4179' });
  await c.addInitScript(() => { Object.entries({ 'machine.model': 'es601', 'machine.region': 'eu', 'tip.start': '1', 'tip.grind': '1', 'app.lang': 'en' }).forEach(([k, v]) => localStorage.setItem(k, v)); });
  await c.addInitScript(() => { const set = window.setTimeout; window.setTimeout = (f, ms, ...a) => set(f, ms > 100_000 ? ms - 100_000 : ms, ...a); });
  const p = await c.newPage(), from = Date.now();
  const till = (s) => p.waitForTimeout(Math.max(0, s * 1000 - (Date.now() - from)));
  const saved = () => p.evaluate(() => JSON.parse(localStorage.getItem('shots') ?? '[]').at(-1));
  await p.goto(url + '#' + encodeURIComponent(JSON.stringify({ name: 'guide', id: 'cold_pressed_double', step: 5 })));
  await till(13);
  check('cold: still running in the pause', !(await saved()), await p.locator('.sh-word').innerText());
  await p.screenshot({ path: `${out}/dock_cold_pause_dark.png` });
  await till(25);
  check('cold: the second burst pours', !(await saved()), await p.locator('.sh-word').innerText());
  await till(68);
  check('cold: 41 s of silence do not end it', !(await saved()), await p.locator('.sh-word').innerText());
  await till(88);
  const s = await saved();
  check('cold: ends where the last burst did, ≈ 75 s', s && Math.abs(s.seconds - 75) < 0.6, s?.seconds);
  check('cold: second burst from ≈ 20 s', s && s.mainStartS != null && Math.abs(s.mainStartS - 20) < 0.6, s?.mainStartS);
  await b.close();
}
const coldRun = cold();

/**
 * An iPhone: the browser answers "prompt" however often the mic was allowed, so nothing listens before the first tap.
 * A shot started by hand can still be given the mic during the soak, and then ends by itself; from then on the brew
 * step listens without a tap; a call that takes the mic away shows, and listening resumes after it.
 */
async function iphone() {
  const b = await launch(phoneWav);
  const c = await b.newContext({ viewport: { width: 390, height: 844 }, deviceScaleFactor: 2, locale: 'en-GB', colorScheme: 'dark' });
  await c.addInitScript(() => {
    Object.entries({ 'machine.model': 'es601', 'machine.region': 'eu', 'tip.start': '1', 'tip.grind': '1', 'app.lang': 'en' }).forEach(([k, v]) => localStorage.setItem(k, v));
    navigator.permissions.query = async () => ({ state: 'prompt' });
    const ask = navigator.mediaDevices.getUserMedia.bind(navigator.mediaDevices);
    navigator.mediaDevices.getUserMedia = async (o) => (window.mic = await ask(o));
  });
  const p = await c.newPage();
  const guide = url + '#' + encodeURIComponent(JSON.stringify({ name: 'guide', id: 'espresso_double', step: 5 }));
  const pill = p.getByRole('button', { name: 'Enable microphone' }), row = p.getByText('Listening for the pump');
  const saved = () => p.evaluate(() => JSON.parse(localStorage.getItem('shots') ?? '[]').at(-1));
  await p.goto(guide);
  await p.waitForTimeout(800);
  check('iphone: first time, the button and no listening', await pill.isVisible() && !(await row.isVisible()), 'button shown');
  await p.locator('.g2-foot .steel-btn').click();
  await p.waitForTimeout(600);
  const offered = await pill.isVisible();
  check('iphone: started by hand, the mic is still offered', offered, offered);
  await p.screenshot({ path: `${out}/phone_hand_mic_dark.png` });
  if (offered) await pill.click();
  await p.waitForTimeout(19_000);
  const s = await saved();
  check('iphone: the pump ends a shot started by hand', s && s.mainStartS != null && Math.abs(s.seconds - s.mainStartS - 9) < 0.6, JSON.stringify(s && [s.seconds, s.mainStartS]));
  await p.evaluate(() => localStorage.setItem('shots', '[]'));
  await p.reload();
  await p.goto('about:blank');
  await p.goto(guide);
  await p.waitForTimeout(1500);
  const again = await row.isVisible();
  check('iphone: allowed once, listens without a tap', again, again);
  if (again) {
    await p.evaluate(() => { window.was = window.mic; window.mic.getAudioTracks()[0].dispatchEvent(new Event('mute')); });
    await p.waitForTimeout(200);
    check('iphone: a call takes the mic: no longer "listening"', await pill.isVisible() && !(await row.isVisible()), 'button back');
    await p.evaluate(() => window.mic.getAudioTracks()[0].dispatchEvent(new Event('unmute')));
    await p.waitForTimeout(1500);
    check('iphone: listens again after it, on a fresh mic', await row.isVisible() && await p.evaluate(() => window.mic !== window.was && window.was.getAudioTracks()[0].readyState === 'ended'), 'row back');
  }
  await b.close();
}
const phoneRun = iphone();

/** A noise before the pulse: the soak must not be counted as extraction. */
async function noise() {
  const b = await launch(noiseWav);
  const c = await b.newContext({ viewport: { width: 390, height: 844 }, locale: 'en-GB', colorScheme: 'dark' });
  await c.grantPermissions(['microphone'], { origin: 'http://localhost:4179' });
  await c.addInitScript(() => { Object.entries({ 'machine.model': 'es601', 'machine.region': 'eu', 'tip.start': '1', 'tip.grind': '1', 'app.lang': 'en' }).forEach(([k, v]) => localStorage.setItem(k, v)); });
  const p = await c.newPage();
  await p.goto(url + '#' + encodeURIComponent(JSON.stringify({ name: 'guide', id: 'espresso_double', step: 5 })));
  await p.waitForTimeout(38_000);
  const s = await p.evaluate(() => JSON.parse(localStorage.getItem('shots') ?? '[]').at(-1));
  check('a noise before the pulse: the extraction is still ≈ 18 s', s && s.mainStartS != null && Math.abs(s.seconds - s.mainStartS - 18) < 0.6, JSON.stringify(s && [s.seconds, s.mainStartS]));
  await b.close();
}
const noiseRun = noise();

const page = await ctx.newPage();
const t0 = Date.now();
await page.goto(url + '#' + encodeURIComponent(JSON.stringify({ name: 'guide', id: 'espresso_single', step: 5 })));
const at = (s) => page.waitForTimeout(Math.max(0, s * 1000 - (Date.now() - t0)));
/** Reads the count ten times a second and keeps every time it went back. */
const watch = (p) => p.evaluate(() => {
  window.back = []; let was = 0;
  setInterval(() => {
    const n = document.querySelector('.sh-n'); if (!n?.querySelector('.roll')) return;
    const v = Number([...n.querySelectorAll('.roll .in')].map((x) => x.textContent).join('') + n.querySelector('small i').textContent);
    if (v < was) window.back.push([was, v]);
    window.peak = was = v;
  }, 50);
});
await watch(page);
// Beside it, a shot timed by hand past the ten seconds of the machine's soak.
const quiet = await browser.newContext({ viewport: { width: 390, height: 844 }, locale: 'en-GB' });
await quiet.addInitScript(() => { Object.entries({ 'machine.model': 'es601', 'machine.region': 'eu', 'tip.start': '1', 'tip.grind': '1', 'app.lang': 'en', 'probe.audio': 'off' }).forEach(([k, v]) => localStorage.setItem(k, v)); });
const hand = await quiet.newPage();
await hand.goto(url + '#' + encodeURIComponent(JSON.stringify({ name: 'guide', id: 'espresso_single', step: 5 })));
await watch(hand);
await hand.locator('.g2-foot .steel-btn').click();
await at(1.5);
check('listening before the pump', await page.getByText('Listening for the pump').isVisible(), 'ear row shown');
await page.screenshot({ path: `${out}/dock_timer_listening_dark.png` });
await at(8);
check('started by the pulse, in pre-infusion', await page.getByText('Soaking, all quiet').isVisible(), 'pre-infusion label');
await page.screenshot({ path: `${out}/dock_timer_pre_dark.png` });
await at(22);
check('main run', await page.locator('.sh-word').innerText().then((s) => /Pressure building|Pouring|usual range/.test(s)), await page.locator('.sh-word').innerText());
await page.screenshot({ path: `${out}/dock_timer_main_dark.png` });
const count = async (p) => p.evaluate(() => ({ back: window.back, peak: window.peak }));
const byHand = await count(hand);
check('timed by hand: past 10 s and never back', byHand.peak > 12 && !byHand.back.length, JSON.stringify(byHand));
check('timed by hand: the extraction has its own line', /Extraction \d+ s/.test(await hand.locator('.sh-note').innerText()), (await hand.locator('.sh-note').innerText()).replace(/\n/g, ' '));
await quiet.close();
await at(36);
const heard = await count(page);
check('heard: past 20 s and never back', heard.peak > 20 && !heard.back.length, JSON.stringify(heard));
const shot = await page.evaluate(() => JSON.parse(localStorage.getItem('shots') ?? '[]').at(-1));
check('stopped by the pump', await page.getByRole('button', { name: 'Next: Taste' }).isEnabled(), 'taste button on');
const end = (await page.locator('.shot2').innerText()).replace(/\n+/g, ' ');
check('over: the extraction is the number, the whole time the line', /\b1[78]\.\d ?s .*28\.\d s with the soak/.test(end), end);
check('total ≈ 28.3 s', shot && Math.abs(shot.seconds - 28.3) < 0.6, shot?.seconds);
check('extraction from ≈ 10.3 s', shot && shot.mainStartS != null && Math.abs(shot.mainStartS - 10.3) < 0.6, shot?.mainStartS);
await page.screenshot({ path: `${out}/dock_timer_heard_done_dark.png` });
await browser.close();
await coldRun;
await phoneRun;
await noiseRun;
server.kill();
process.exit(fail ? 1 : 0);
