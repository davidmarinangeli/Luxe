// The guide's painted pictures (src/screens/painted.tsx) as plain shapes for the Android app: one drawing, two apps.
// Writes app/src/main/assets/painted.json (PaintedStep.kt draws it) and things.json (Thing.kt). Runs with `npm run companion`.
import { readFileSync, writeFileSync } from 'node:fs';
import { createServer } from 'vite';

const vite = await createServer({ server: { middlewareMode: true, watch: null }, optimizeDeps: { noDiscovery: true, include: [] }, appType: 'custom', logLevel: 'error' });
const { PaintedStep } = await vite.ssrLoadModule('/src/screens/painted.tsx');
const r1 = (v) => Math.round(Number(v) * 100) / 100;

const hex = (n) => Math.round(Math.max(0, Math.min(255, n))).toString(16).padStart(2, '0');
/** Any CSS colour of the drawings as #AARRGGBB; a theme colour keeps its name. */
function colour(c) {
  if (c.startsWith('var(')) return c.slice(9, -1);
  if (c.startsWith('url(')) return `@${c.slice(8, -1)}`;
  if (c.startsWith('#')) { const s = c.slice(1); return `#ff${s.length === 3 ? [...s].map((x) => x + x).join('') : s}`; }
  const n = c.match(/[\d.]+/g).map(Number);
  if (c.startsWith('rgb')) return `#${hex((n[3] ?? 1) * 255)}${n.slice(0, 3).map(hex).join('')}`;
  if (c.startsWith('hsl')) {
    const [h, s, l] = [n[0], n[1] / 100, n[2] / 100], a = s * Math.min(l, 1 - l), f = (k0) => { const k = (k0 + h / 30) % 12; return l - a * Math.max(-1, Math.min(k - 3, 9 - k, 1)); };
    return `#ff${hex(f(0) * 255)}${hex(f(8) * 255)}${hex(f(4) * 255)}`;
  }
  throw new Error(`colour ${c}`);
}

const INHERIT = ['fill', 'stroke', 'stroke-width', 'stroke-opacity', 'stroke-linecap', 'font-size', 'font-weight', 'text-anchor'];
let grads, clips, view;
const list = (k) => (k == null || k === false || k === true ? [] : Array.isArray(k) ? k.flatMap(list) : [k]);
const str = (k) => list(k).join('');

function walk(node, inh, out) {
  for (const v of list(node)) {
    if (typeof v !== 'object') continue;
    const { type, props: p } = v;
    if (typeof type === 'function') {
      // The two numbers in the machine's window belong to the owner: the app draws them.
      if (type.name === 'Lcd' && p.n < 0) out.push({ t: 'lcd', x: p.x, y: 182, k: 1.05, n: p.n === -1 ? 'mine' : 'rec', a: inh.opacity });
      else walk(type(p), inh, out);
      continue;
    }
    if (type === 'svg') { view = p.viewBox.split(' ').map(r1); walk(p.children, inh, out); continue; }
    if (type === 'defs' || typeof type !== 'string') { walk(p.children, inh, out); continue; }
    if (type === 'linearGradient' || type === 'radialGradient') {
      grads[p.id.slice(3)] = { r: type === 'radialGradient' ? 1 : 0, down: Number(p.y2) === 1 ? 1 : 0, s: list(p.children).map(({ props: s }) => { const c = colour(s['stop-color']); return [Number(s.offset), s['stop-opacity'] == null ? c : `#${hex(s['stop-opacity'] * 255)}${c.slice(3)}`]; }) };
      continue;
    }
    if (type === 'clipPath') { const c = list(p.children)[0].props; clips[p.id] = [c.x, c.y, c.width, c.height, c.rx].map(Number); continue; }
    const now = { ...inh, opacity: inh.opacity * Number(p.opacity ?? 1) };
    for (const k of INHERIT) if (p[k] != null) now[k] = p[k];
    if (type === 'g') {
      const move = p.class || (p.style?.transform ? 'up' : '');
      const dy = p.style?.transform ? Number(p.style.transform.match(/-?[\d.]+/)[0]) : undefined;
      if (move || p['clip-path']) { const kids = []; walk(p.children, now, kids); out.push({ t: 'g', c: move || undefined, dy, clip: p['clip-path'] ? clips[p['clip-path'].slice(5, -1)] : undefined, k: kids }); } else walk(p.children, now, out);
      continue;
    }
    const s = { t: { rect: 'r', circle: 'o', ellipse: 'o', path: 'p', text: 't' }[type] };
    if (!s.t) throw new Error(type);
    if (type === 'rect') s.b = [p.x ?? 0, p.y ?? 0, p.width, p.height, p.rx ?? 0].map(r1);
    if (type === 'circle') s.b = [p.cx, p.cy, p.r, p.r].map(r1);
    if (type === 'ellipse') s.b = [p.cx, p.cy, p.rx, p.ry].map(r1);
    if (type === 'path') s.d = p.d.replace(/\d+\.\d{3,}/g, r1);
    if (type === 'text') { s.b = [r1(p.x), r1(p.y), Number(now['font-size'])]; s.s = str(p.children); s.at = { middle: 1, end: 2 }[now['text-anchor']] ?? 0; s.w = Number(now['font-weight'] ?? 400); }
    if (now.fill !== 'none') s.f = colour(now.fill ?? '#000');
    if (now.stroke && now.stroke !== 'none') { const c = colour(now.stroke); s.l = now['stroke-opacity'] == null ? c : `#${hex(now['stroke-opacity'] * 255)}${c.slice(3)}`; s.lw = Number(now['stroke-width'] ?? 1); if (now['stroke-linecap']) s.cap = 1; }
    if (now.opacity < 1) s.a = r1(now.opacity);
    if (p.class) out.push({ t: 'g', c: p.class, k: [s] }); else out.push(s);
  }
}

const pics = {}, BEATS = { wheel: 1, panel: 1, select: 2, froth: 1, frothgo: 1, size: 1, dots: 1, start: 1, basket: 3, tamp: 3, lock: 2, jug: 1 };
grads = {};
// Each basket has its own size while it is being fitted.
const ALL = [...Object.entries(BEATS).flatMap(([art, n]) => Array.from({ length: n }, (_, beat) => [`${art}${beat}`, art, beat])), ['basketsingle0', 'basket', 0, 'single'], ['basketluxe0', 'basket', 0, 'luxe']];
for (const [name, art, beat, basket] of ALL) {
  const shapes = {}; let k;
  for (const low of [true, false]) { clips = {}; k = []; walk({ type: PaintedStep, props: { art, beat, low, mine: -1, rec: -2, basket } }, { opacity: 1 }, k); shapes[low ? 'low' : 'wide'] = view; }
  pics[name] = { ...shapes, k };
}
const file = new URL('../../app/src/main/assets/painted.json', import.meta.url);
writeFileSync(file, JSON.stringify({ grads, pics }));

// The ingredients of My kitchen, the same way.
const { Thing } = await vite.ssrLoadModule('/src/screens/things.tsx');
const M = JSON.parse(readFileSync(new URL('../src/gen/machine.json', import.meta.url), 'utf8'));
const things = {};
grads = {};
for (const { id } of M.ingredients) { const k = []; walk({ type: Thing, props: { id, h: 84 } }, { opacity: 1 }, k); things[id] = { low: view, wide: view, k }; }
// Where Luxe is used (the first opening), beside them: same file, same way to draw.
const { PlaceArt } = await vite.ssrLoadModule('/src/screens/places.tsx');
const { OBJECTS } = await vite.ssrLoadModule('/src/screens/things.tsx');
for (const id of OBJECTS) { const k = []; walk({ type: Thing, props: { id, h: 84 } }, { opacity: 1 }, k); things[id] = { low: view, wide: view, k }; }
const own = grads; grads = {};
// The machines one can own (machines.tsx).
const { MachineArt } = await vite.ssrLoadModule('/src/screens/machines.tsx');
for (const { id } of M.models) { const k = []; walk({ type: MachineArt, props: { id } }, { opacity: 1 }, k); things[`machine_${id}`] = { low: view, wide: view, k }; }
for (const kind of ['hand', 'dock']) { const k = []; walk({ type: PlaceArt, props: { kind } }, { opacity: 1 }, k); things[`place_${kind}`] = { low: view, wide: view, k }; }
for (const id of Object.keys(grads)) if (own[id]) throw new Error(`two gradients ${id}`);
Object.assign(grads, own);
writeFileSync(new URL('things.json', file), JSON.stringify({ grads, pics: things }));
await vite.close();
console.log(`painted.json: ${Object.keys(pics).length} pictures, things.json: ${Object.keys(things).length}`);
process.exit(0);
