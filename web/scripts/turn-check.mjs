// Turning the phone with a page open must end in the page one gets by opening it that way round:
// `npm run build && npm run check:turn [-- folder for pictures]`. The insets come late, as in the iPhone app.
import { spawn } from 'node:child_process';
import { mkdirSync } from 'node:fs';
import { createRequire } from 'node:module';

const require = createRequire(import.meta.url);
let chromium;
try { ({ chromium } = require('playwright')); } catch { ({ chromium } = require(`${process.env.NODE_PATH ?? ''}/playwright`)); }
const out = process.argv[2]; if (out) mkdirSync(out, { recursive: true });
const server = spawn(process.execPath, ['node_modules/vite/bin/vite.js', 'preview', '--port', '4179', '--strictPort'], { stdio: 'pipe' });
process.on('exit', () => server.kill());
await new Promise((r) => server.stdout.on('data', (d) => String(d).includes('4179') && r()));

const UP = { width: 402, height: 874, sa: 't:62;b:34' }, SIDE = { width: 874, height: 402, sa: 'l:62;r:62;b:20' };
const browser = await chromium.launch();
let bad = 0;
const insets = (page, sa) => page.evaluate((sa) => {
  const st = document.getElementById('sa') ?? document.head.appendChild(Object.assign(document.createElement('style'), { id: 'sa' }));
  st.textContent = `:root:root { --sa-t: 0px; --sa-r: 0px; --sa-b: 0px; --sa-l: 0px; ${sa.split(';').map((x) => `--sa-${x.replace(':', ': ')}px;`).join(' ')} }`;
}, sa);
const turn = async (page, to) => { await page.setViewportSize({ width: to.width, height: to.height }); await page.waitForTimeout(80); await insets(page, to.sa); await page.waitForTimeout(1900); };
const open = async (at, route) => {
  const ctx = await browser.newContext({ viewport: { width: at.width, height: at.height }, isMobile: true, hasTouch: true, locale: 'en-GB', reducedMotion: 'reduce' });
  await ctx.addInitScript(() => { localStorage.setItem('machine.model', 'es601'); localStorage.setItem('app.lang', 'en'); });
  const page = await ctx.newPage();
  await page.goto('http://localhost:4179/Luxe/#' + encodeURIComponent(JSON.stringify(route)));
  await page.waitForTimeout(150); await insets(page, at.sa); await page.waitForTimeout(1900);
  return page;
};
/** How wide the page thinks it is, and the painted scene as a small picture. */
const look = (page) => page.evaluate(() => {
  const small = Object.assign(document.createElement('canvas'), { width: 60, height: 40 }), x = small.getContext('2d');
  for (const c of document.querySelectorAll('.brewscene canvas')) if (c.width) x.drawImage(c, 0, 0, 60, 40);
  return { wide: innerWidth, scene: [...x.getImageData(0, 0, 60, 40).data] };
});
await Promise.all([['home', { name: 'home' }], ['brew', { name: 'guide', id: 'espresso_single', step: 5 }]].map(async ([name, route]) => {
  const turned = await open(UP, route), up = await look(turned);
  const opened = await open(SIDE, route), want = await look(opened);
  await turn(turned, SIDE); const side = await look(turned);
  if (out) { await turned.screenshot({ path: `${out}/${name}_turned.png` }); await opened.screenshot({ path: `${out}/${name}_opened.png` }); }
  await turn(turned, UP); const back = await look(turned); if (out) await turned.screenshot({ path: `${out}/${name}_back.png` });
  for (const [what, a, b] of [['on its side', side, want], ['upright again', back, up]]) {
    const off = a.scene.reduce((n, v, k) => n + Math.abs(v - b.scene[k]), 0) / a.scene.length, ok = a.wide === b.wide && off < 1; if (!ok) bad++;
    console.log(ok ? 'ok  ' : 'FAIL', `${name} ${what}:`, `${a.wide} wide (opened so: ${b.wide}), the scene differs by ${off.toFixed(2)}`);
  }
}));
await browser.close(); server.kill();
process.exit(bad ? 1 : 0);
