// The skins of the twelve pottery cups as pictures: `npm run cupskins`, after a change to src/potbake.ts. About 30 s.
// Writes src/cupskins/<cup>.webp (all the way round, 2048 dots wide) and small.webp (every cup, 640 wide, for the shelves).
// In each, a cup is its colour and under it its lean and gloss; both stand on their head, as a texture wants them.
import { writeFileSync, mkdirSync } from 'node:fs';
import { createRequire } from 'node:module';
import { createServer } from 'vite';

const require = createRequire(import.meta.url);
let chromium;
try { ({ chromium } = require('playwright')); } catch { ({ chromium } = require(`${process.env.NODE_PATH ?? ''}/playwright`)); }
const vite = await createServer({ server: { port: 4199, strictPort: true, watch: null }, logLevel: 'error' }); await vite.listen();
const b = await chromium.launch(), p = await b.newPage(); p.on('pageerror', (e) => { console.error(e.message); process.exitCode = 1; });
await p.goto('http://localhost:4199/Luxe/gear.html');
const names = await p.evaluate(async () => {
  const { BAKE } = await import('/Luxe/src/potbake.ts'), { VERT } = await import('/Luxe/src/potshader.ts'), { POTS, SPLIT, tallOf, skinHeight } = await import('/Luxe/src/pots.ts');
  const cv = document.createElement('canvas'), gl = cv.getContext('webgl2', { antialias: false, alpha: false, preserveDrawingBuffer: true });
  const lay = (k, W, second) => {
    const pr = gl.createProgram(), H = skinHeight(k, W);
    for (const [t, s] of [[gl.VERTEX_SHADER, VERT], [gl.FRAGMENT_SHADER, BAKE(POTS.indexOf(k))]]) { const sh = gl.createShader(t); gl.shaderSource(sh, s); gl.compileShader(sh); if (!gl.getShaderParameter(sh, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(sh)); gl.attachShader(pr, sh); }
    gl.linkProgram(pr); gl.useProgram(pr); cv.width = W; cv.height = H; gl.viewport(0, 0, W, H);
    const at = (n) => gl.getUniformLocation(pr, n);
    gl.uniform1f(at('uTall'), tallOf(k)); gl.uniform1f(at('uPx'), 2 * Math.PI / W); gl.uniform2f(at('uSize'), W, H); gl.uniform1f(at('uSplit'), SPLIT); gl.uniform1i(at('uSecond'), second);
    gl.drawArrays(gl.TRIANGLES, 0, 3); gl.deleteProgram(pr); return cv;
  };
  const sheet = (ks, W, q, most) => {
    const c = document.createElement('canvas'), x = c.getContext('2d'); c.width = W; c.height = ks.reduce((s, k) => s + 2 * skinHeight(k, W), 0);
    let y = 0; for (const k of ks) for (const second of [0, 1]) { const H = skinHeight(k, W); x.setTransform(1, 0, 0, -1, 0, y + H); x.drawImage(lay(k, W, second), 0, 0); y += H; }
    let d = c.toDataURL('image/webp', q); for (; d.length * .75 > most && q > .5; d = c.toDataURL('image/webp', q)) q -= .06; return d; // clay is all grain: it may be a little softer
  };
  window.sheet = (k) => k === 'small' ? sheet(POTS, 640, .86, 3e5) : sheet([k], 2048, .82, 19e4);
  return ['small', ...POTS];
});
mkdirSync('src/cupskins', { recursive: true });
let all = 0;
for (const n of names) { const d = Buffer.from((await p.evaluate((k) => window.sheet(k), n)).split(',')[1], 'base64'); all += d.length; writeFileSync(`src/cupskins/${n}.webp`, d); console.log(n, Math.round(d.length / 1024), 'KB'); }
console.log('all', Math.round(all / 1024), 'KB');
await b.close(); await vite.close(); process.exit();
