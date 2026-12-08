// node render.mjs <scene[,scene]|all> <dark|light|both> [frame]   → out/<theme>/<scene>/NNN.png
import { chromium } from 'playwright';
import fs from 'node:fs';
import http from 'node:http';
import path from 'node:path';
const root = path.resolve(import.meta.dirname, '../..');
const srv = http.createServer((req, res) => {
  const p = path.join(root, decodeURIComponent(req.url.split('?')[0]));
  if (!p.startsWith(root) || !fs.existsSync(p) || fs.statSync(p).isDirectory()) { res.writeHead(404); res.end(); return; }
  const ext = path.extname(p); res.writeHead(200, { 'content-type': { '.js': 'text/javascript', '.html': 'text/html', '.ttf': 'font/ttf' }[ext] || 'application/octet-stream' });
  fs.createReadStream(p).pipe(res);
}).listen(0);
const port = srv.address().port;
const { SCENE_ORDER } = await import('./order.mjs');
const [sel = 'all', th = 'both', only] = process.argv.slice(2);
const scenes = sel === 'all' ? SCENE_ORDER : sel.split(',');
const themes = th === 'both' ? ['dark', 'light'] : [th];
const browser = await chromium.launch({ args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader', '--ignore-gpu-blocklist'] });
for (const theme of themes) for (const scene of scenes) {
  const page = await browser.newPage({ viewport: { width: 1000, height: 1200 } });
  page.on('pageerror', (e) => console.log('pageerror', scene, e.message));
  page.on('console', (m) => { if (m.type() === 'error') console.log('console', scene, m.text()); });
  await page.goto(`http://127.0.0.1:${port}/tools/setup-art/index.html?scene=${scene}&theme=${theme}`);
  await page.waitForFunction('window.ready === true', null, { timeout: 120000 });
  const n = await page.evaluate('window.frames');
  const dir = path.join(import.meta.dirname, 'out', theme, scene); fs.mkdirSync(dir, { recursive: true });
  const meta = await page.evaluate('window.meta()');
  if (meta) fs.writeFileSync(path.join(dir, 'meta.json'), JSON.stringify(meta));
  const t0 = Date.now();
  for (let i = 0; i < n; i++) {
    if (only !== undefined && i !== +only) continue;
    const d = await page.evaluate(([i, n]) => window.frame(i, n), [i, n]);
    fs.writeFileSync(path.join(dir, String(i).padStart(3, '0') + '.png'), Buffer.from(d.split(',')[1], 'base64'));
  }
  console.log(theme, scene, n, 'frames', ((Date.now() - t0) / 1000).toFixed(1) + 's');
  await page.close();
}
await browser.close(); srv.close();
