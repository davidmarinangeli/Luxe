// The "Buy me a coffee" scene: a shot pours into a cup standing in the snow (December to February), or on the
// counter the rest of the year. Plain canvas 2D. The phone draws the same scene in ui/components/CoffeeScene.kt.
// The group, handle and spouts follow Ninja's front photo of the ES601EU, in units of the handle cap's width.

import { cupLook, cupPainter, outline, seeThrough, type Cup } from './cups';

type Ctx = CanvasRenderingContext2D;
type Stops = [number, string][];
export interface Rect { x: number; y: number; w: number; h: number }
export interface SceneGeo {
  cup: { x: number; y: number; h: number };
  /** What the machine is drawn from; the cup's height when left out. */
  unit?: number;
  /** Where the coffee leaves the two spouts. */
  spoutY: number;
  /** Horizon: the far edge of the snow, or of the counter. */
  ground: number;
}
export interface SceneOptions {
  back: HTMLCanvasElement; front: HTMLCanvasElement; w: number; h: number; dark: boolean; snow: boolean; geo: SceneGeo;
  /** The main button: snow settles along its top edge. */
  button?: () => Rect | null;
  /** The words: the snow thins out over them. */
  quiet?: Rect;
  /** Any drink instead of the espresso: its glass and what is in it, bottom up. The group keeps the size of [geo.unit]. */
  drink?: SceneDrink;
  /** How full each layer should be now, and whether coffee is running. Without it the drink pours itself once. */
  live?: () => { fills: number[]; flow: boolean };
  /** Only the glass, full: the same one as under the spouts, for the lists. [lit]: the layer being changed. */
  bare?: { lit?: number; /** The wall, clear (0) to solid (1). */ solid?: number; /** Handle and saucer, in (0) to out (1). */ grow?: number; /** The coffee's surface, up or down in heights of the cup. */ bob?: number; /** Turned round itself, in radians. */ spin?: number };
  /** Only the machine's group. */
  rig?: boolean;
  /** Already poured: the cup came back from somewhere, full. */
  full?: boolean;
  /** The cup is somewhere else for a moment. */
  away?: (poured: boolean) => boolean;
  /** Away from the machine: the glass alone, or a steel jug that pours the layers still rising. */
  hand?: 'glass' | 'jug';
}
export interface SceneDrink {
  /** Width of the rim in heights of the glass; [round] 0 (straight walls) to 1 (a bowl). */
  ratio: number; round: number; hot: boolean; brown: boolean;
  layers: { f: number; color: string; ice?: boolean }[];
  /** What lies on the full glass. */
  tops?: Topping[];
  /** The cup it is served in; the double-walled glass when left out. */
  cup?: Cup;
  /** Halfway to another cup: the outline is [k] of the way there, the material is still [cup]'s. */
  turn?: { to: Cup; k: number };
}
type Topping = 'cream' | 'drizzle' | 'cocoa' | 'cinnamon' | 'shavings' | 'nuts';
export interface Scene { start(): void; stop(): void; pour(): void; still(): void; gust(): void; shake(): void }

/** Snow falls from December to February. */
export const isSnowSeason = (d = new Date()): boolean => d.getMonth() === 11 || d.getMonth() <= 1;

let TAU = Math.PI * 2;
function clamp(v: number, a: number, b: number) { return v < a ? a : v > b ? b : v; }
function lerp(a: number, b: number, t: number) { return a + (b - a) * t; }
/** Smoothstep. */
function ss(a: number, b: number, v: number) { let t = clamp((v - a) / (b - a), 0, 1); return t * t * (3 - 2 * t); }
function rng(seed: number) { return function () { seed = (seed * 16807) % 2147483647; return (seed - 1) / 2147483646; }; }
function noise(t: number, k: number) { return Math.sin(t * 1.3 + k) * .5 + Math.sin(t * 2.7 + k * 2.1) * .3 + Math.sin(t * 5.1 + k * .7) * .2; }
function layer(w: number, h: number, scale: number): [HTMLCanvasElement, Ctx] { let c = document.createElement('canvas'); c.width = Math.max(1, Math.round(w * scale)); c.height = Math.max(1, Math.round(h * scale)); let x = c.getContext('2d')!; x.scale(scale, scale); return [c, x]; }
function softDot(size: number, rgb: string, core: number) {
  let l = layer(size, size, 1), g = l[1].createRadialGradient(size / 2, size / 2, 0, size / 2, size / 2, size / 2);
  g.addColorStop(0, 'rgba(' + rgb + ',1)'); g.addColorStop(core, 'rgba(' + rgb + ',.85)'); g.addColorStop(1, 'rgba(' + rgb + ',0)');
  l[1].fillStyle = g; l[1].fillRect(0, 0, size, size); return l[0];
}

const floorOf = (k?: Cup) => { const l = cupLook(k); return l ? l.floor + (seeThrough(k) ? 0 : .04) : .13; };

export function mountCoffeeScene(o: SceneOptions): Scene {
  let W = o.w, H = o.h, G = o.geo, dark = o.dark, snowy = o.snow;
  // At most twice the pixels, and only one each in a big desktop window.
  let DPR = W * H > 1.6e6 ? 1 : Math.min(o.bare && !o.bare.spin && !o.bare.bob ? 3 : 2, Math.max(1, window.devicePixelRatio || 1));
  [o.back, o.front].forEach(function (c) { c.width = Math.round(W * DPR); c.height = Math.round(H * DPR); });
  let B = o.back.getContext('2d')!, F = o.front.getContext('2d')!;
  B.setTransform(DPR, 0, 0, DPR, 0, 0); F.setTransform(DPR, 0, 0, DPR, 0, 0);
  let R = rng(77), t = 0, last = 0, raf = 0;
  let pull = { on: false, p: 0, dur: 9 }, wind = 0, gustV = 0;
  const bare = o.bare;
  let flakeSharp = softDot(bare ? 1 : 32, dark ? '244,247,250' : '255,255,255', .55), flakeSoft = softDot(bare ? 1 : 64, dark ? '214,224,234' : '255,255,255', .12);
  let puffSprite = softDot(bare ? 1 : 128, dark ? '222,228,234' : '255,255,255', .02);

  /* ---------- the cup: a low double-walled espresso glass, about as wide as it is tall ---------- */
  let dk = o.drink, g = G.cup, gh = g.h, D = (G.unit ?? gh) * .8, topW = gh * (dk?.ratio ?? 1.16), look = cupLook(dk?.cup), botW = topW * (look ? outline(dk!.cup!, 1) * 1.02 : .552), eo = dk ? lerp(9, 3.6, dk.round) : 3.6, ei = dk ? lerp(9, 2.9, dk.round) : 2.9, rx = topW * .48, ry = rx * .13;
  // Another cup than the glass: its own outline, and a wall that turns clear while it fills, so the level can be read.
  const from = dk?.cup ?? 'glass', to = dk?.turn?.to ?? from, tk = dk?.turn?.k ?? 0, opaque = !seeThrough(from);
  const between = (f: (k: Cup) => number) => (tk ? lerp(f(from), f(to), tk) : f(from));
  const deep = between((k) => (opaque || tk ? cupLook(k)?.deep ?? .13 : .13));
  const own = look ? cupPainter({ kind: from, x: g.x, y: g.y, h: gh, w: topW, dark, grow: o.bare?.grow, spin: o.bare?.spin,
    shape: tk ? { out: (u) => between((k) => outOf(k, u)), deep, wall: between((k) => cupLook(k)?.wall ?? .06) } : undefined }) : null;
  if (tk) ry = rx * deep;
  let top = g.y - gh, inBot = g.y - gh * lerp(floorOf(dk?.cup), floorOf(dk?.turn?.to ?? dk?.cup), dk?.turn?.k ?? 0), SX = D * .37, tipY = G.spoutY;
  /** Half the width of a cup's wall at [u], and of the room inside it, in halves of the rim. */
  function outOf(k: Cup, u: number) { return outline(k, u, eo); }
  function outer(y: number) { const u = clamp((y - top) / gh, 0, 1); return topW * .5 * between((k) => outOf(k, u)); }
  function halfAt(y: number) { return tk ? lerp(roomOf(from, y), roomOf(to, y), tk) : roomOf(from, y); }
  function roomOf(k: Cup, y: number) { if (k !== 'glass') return Math.max(1, topW * .5 * (outline(k, clamp((y - top) / (gh - topW * .5 * cupLook(k)!.deep * .62), 0, 1)) - cupLook(k)!.wall * 1.4)); let u = clamp((y - top) / (inBot - top), 0, 1); return topW * .468 * Math.pow(Math.max(0, 1 - Math.pow(u, ei)), 1 / 1.9) * (1 - .06 * ss(0, .3, u)); }
  function shape(c: Ctx, fn: (y: number) => number, y0: number, y1: number, open?: boolean) {
    let n = 40, i, y; c.beginPath();
    for (i = 0; i <= n; i++) { y = y0 + (y1 - y0) * Math.sin(i / n * Math.PI / 2); c.lineTo(g.x - fn(y), y); }
    for (i = n; i >= 0; i--) { y = y0 + (y1 - y0) * Math.sin(i / n * Math.PI / 2); c.lineTo(g.x + fn(y), y); }
    if (!open) c.closePath();
  }
  function levelY(f: number) { return lerp(inBot, top + gh * .06, f); }
  function fillOf(p: number) { return ss(.05, .98, p) * .74; }

  /* ---------- a drink of layers: what is in it now, the layers rising one after the other ---------- */
  let now = o.live ? o.live().fills.slice() : dk ? dk.layers.map(() => 0) : [], flowA = 0, head = 0, self = 0, tip = 0, milkCol = '#f4ead9';
  const total = () => now.reduce((a, v, i) => a + v * dk!.layers[i].f, 0);
  // A full cup is full to just under its rim, or an opaque one would hide its drink; a glass shows how high each drink stands.
  const brim = dk ? dk.layers.reduce((a, l) => a + l.f, 0) : 1;
  const surfOf = (k: Cup) => (seeThrough(k) ? lerp(inBot, top + gh * .07, Math.min(1, total() * 1.04)) : lerp(inBot, top + topW * .5 * cupLook(k)!.deep * .55, Math.min(1, total() / brim)));
  const surfY = () => between(surfOf) + gh * (bare?.bob ?? 0);
  const flat = between((k) => (seeThrough(k) ? .15 : cupLook(k)!.deep * .92));
  let solid = o.bare?.solid ?? 1;
  if (o.full && dk) { self = 99; now = dk.layers.map(() => 1); }
  function drinkStep(dt: number) {
    self += dt;
    if (opaque && bare?.solid == null) { const part = total() / brim, clear = bare ? (bare.lit ?? -1) >= 0 : part > .01 && part < .985; solid = self > 9 ? (clear ? 0 : 1) : clamp(solid + (clear ? -dt * 5 : dt * 1.6), 0, 1); }
    const want = o.live ? o.live() : { fills: dk!.layers.map(() => 1), flow: dk!.brown && self < 2.6 };
    flowA = clamp(flowA + (want.flow ? dt * 6 : -dt * 3.5), 0, 1); head = want.flow ? Math.min(1, head + dt * 3.2) : flowA > 0 ? head : 0;
    if (o.hand === 'jug') {
      const i = now.findIndex((v, k) => v < (want.fills[k] ?? 0) - .004);
      tip = clamp(tip + (i >= 0 ? dt * 2.6 : -dt * 1.8), 0, 1); if (i >= 0) milkCol = dk!.layers[i].color;
    }
    // Nothing runs before the jug is tipped.
    if (o.hand === 'jug' && tip < .7) return;
    let q = Math.max(.14, (o.live ? 1.4 : 1.1) * want.fills.reduce((a, v, i) => a + Math.abs(v - now[i]) * dk!.layers[i].f, 0)) * dt;
    if (!o.live && dk!.brown && head < 1 && self < 1) q = 0;
    for (let i = now.length - 1; i >= 0; i--) if (now[i] > want.fills[i]) now[i] = Math.max(want.fills[i], now[i] - q * 3 / dk!.layers[i].f);
    for (let i = 0; i < now.length && q > 0; i++) if (now[i] < want.fills[i]) { const d = Math.min(q / dk!.layers[i].f, want.fills[i] - now[i]); now[i] += d; q -= d * dk!.layers[i].f; }
  }
  const rgb = (h: string): number[] => (h.startsWith('#') ? [1, 3, 5].map((i) => parseInt(h.slice(i, i + 2), 16)) : h.match(/[\d.]+/g)!.slice(0, 3).map(Number));
  const tint = (h: string, to: number[], k: number) => { const a = rgb(h); return `rgb(${a.map((v, i) => Math.round(v + (to[i] - v) * k)).join(',')})`; };
  const light = (h: string) => { const [r, q, b] = rgb(h); return (r * .3 + q * .59 + b * .11) / 255; };
  function paintDrink(c: Ctx) {
    const all = total(); if (all < .012) return;
    const sy = surfY(), sh = halfAt(sy) - .5, ey = sh * flat, seen = dk!.layers.map((l, i) => ({ ...l, now: now[i] * l.f })).filter((l) => l.now > .002);
    c.save(); shape(c, halfAt, sy, inBot); c.clip();
    // the layers run into each other where they meet: milk clouds into coffee, foam sits on top with a sharper edge
    const lg = c.createLinearGradient(0, inBot, 0, sy); let acc = 0;
    seen.forEach((l, i) => {
      const a = acc / all, b = (acc + l.now) / all, dark = light(l.color) < .3, soft = Math.min((b - a) * .45, light(l.color) > .85 ? .03 : .1);
      lg.addColorStop(clamp(i ? a + soft : 0, 0, 1), dark ? tint(l.color, [16, 6, 2], .45) : tint(l.color, [120, 84, 52], .1));
      lg.addColorStop((a + b) / 2, dark ? tint(l.color, [120, 58, 20], .16) : l.color); lg.addColorStop(clamp(i < seen.length - 1 ? b - soft : 1, 0, 1), dark ? tint(l.color, [150, 82, 34], .3) : l.color);
      acc += l.now;
    });
    c.fillStyle = lg; c.fillRect(g.x - topW, sy, topW * 2, gh);
    if (bare?.lit != null && bare.lit >= 0) {
      const below = now.slice(0, bare.lit).reduce((a, v, i) => a + v * dk!.layers[i].f, 0) / all, own = now[bare.lit] * dk!.layers[bare.lit].f / all, y1 = lerp(inBot, sy, below), y0 = lerp(inBot, sy, below + own);
      c.fillStyle = 'rgba(255,190,100,.3)'; c.fillRect(g.x - topW, y0, topW * 2, y1 - y0); c.fillStyle = '#ffb14a'; c.fillRect(g.x - topW, y0, topW * 2, 1.5); c.fillRect(g.x - topW, y1 - 1.5, topW * 2, 1.5);
    }
    // coffee tumbling in while it pours
    if (flowA > .1) for (let i = 0; i < 24; i++) {
      const k = (t * (.24 + (i % 5) * .045) + i * .137) % 1, xx = g.x + (i % 2 ? SX : -SX) * .8 + Math.sin(i * 2.4 + t * .4) * sh * .36, yy = sy + k * (inBot - sy) * .92;
      c.globalAlpha = Math.sin(k * Math.PI) * .3 * (1 - k) * flowA; c.fillStyle = i % 3 ? '#b9702f' : '#dba05c'; c.beginPath(); c.ellipse(xx, yy, gh * .05 + (i % 4) * gh * .012, gh * .03 + (i % 3) * gh * .014, 0, 0, TAU); c.fill();
    }
    c.globalAlpha = 1;
    if (seen.some((l) => l.ice)) for (let i = 0; i < 6; i++) {
      const s = topW * .25, up = Math.min(1, all * 1.6), yy = sy + s * (.32 + (i >> 1) * 1.02 + (i % 2) * .4), xx = g.x + (i % 2 ? 1 : -1) * topW * (.13 + (i % 3) * .035), a = (i * 1.7) % 1.1 - .5 + Math.sin(t * .5 + i) * .03;
      if (yy + s * .6 > inBot) continue;
      c.save(); c.globalAlpha = up; c.translate(xx, yy); c.rotate(a);
      const q = c.createLinearGradient(-s / 2, -s / 2, s / 2, s / 2); q.addColorStop(0, 'rgba(255,255,255,.62)'); q.addColorStop(.45, 'rgba(255,255,255,.12)'); q.addColorStop(1, 'rgba(255,255,255,.3)');
      c.beginPath(); c.roundRect(-s / 2, -s / 2, s, s, s * .2); c.fillStyle = q; c.fill(); c.strokeStyle = 'rgba(255,255,255,.55)'; c.lineWidth = 1; c.stroke();
      c.beginPath(); c.roundRect(-s * .32, -s * .34, s * .5, s * .2, s * .08); c.fillStyle = 'rgba(255,255,255,.3)'; c.fill(); c.restore();
    }
    const sd = c.createLinearGradient(g.x - sh, 0, g.x + sh, 0), pale = light(seen[seen.length - 1].color) > .6, k = pale ? .55 : 1;
    ([[0, `rgba(8,3,1,${.5 * k})`], [.18, 'rgba(8,3,1,.05)'], [.32, 'rgba(255,225,180,.15)'], [.72, 'rgba(8,3,1,.05)'], [1, `rgba(8,3,1,${.5 * k})`]] as Stops).forEach((q) => sd.addColorStop(q[0], q[1]));
    c.fillStyle = sd; c.fillRect(g.x - topW, sy, topW * 2, gh);
    const low = c.createRadialGradient(g.x + botW * .12, inBot, 0, g.x + botW * .12, inBot, botW * .6); low.addColorStop(0, 'rgba(226,140,60,.34)'); low.addColorStop(1, 'rgba(226,140,60,0)'); c.fillStyle = low; c.fillRect(g.x - topW, sy, topW * 2, gh);
    c.restore();
    // the surface
    const floes = () => { if (opaque && seen.some((l) => l.ice)) [[-.42, .1, .5], [.3, -.35, -.3], [.12, .45, .2]].forEach(([a, b, turn], i) => {
      const s = topW * .2, xx = g.x + sh * a, yy = sy + ey * b + Math.sin(t * .8 + i * 2) * .5; c.save(); c.translate(xx, yy); c.rotate(turn * .5);
      c.beginPath(); c.roundRect(-s / 2, -s * .34, s, s * .52, s * .12); const q = c.createLinearGradient(-s / 2, -s * .34, s / 2, s * .2); q.addColorStop(0, 'rgba(250,253,255,.92)'); q.addColorStop(.5, 'rgba(214,226,234,.5)'); q.addColorStop(1, 'rgba(236,244,249,.72)'); c.fillStyle = q; c.fill(); c.strokeStyle = 'rgba(255,255,255,.7)'; c.lineWidth = Math.max(.6, gh * .006); c.stroke(); c.restore();
    }); };
    const tc = seen[seen.length - 1].color, milk = light(tc) > .6 && seen.some((l) => light(l.color) < .3);
    c.save(); c.beginPath(); c.ellipse(g.x, sy, sh, ey, 0, 0, TAU); c.clip();
    const sg = c.createRadialGradient(g.x - sh * .25, sy - ey * .3, 0, g.x, sy, sh); sg.addColorStop(0, tint(tc, [255, 255, 255], .28)); sg.addColorStop(.62, tc); sg.addColorStop(1, milk ? '#c98d52' : tint(tc, [60, 28, 8], .3));
    c.fillStyle = sg; c.fillRect(g.x - sh, sy - ey, sh * 2, ey * 2); c.lineCap = 'round'; c.lineWidth = Math.max(1, gh * .008);
    for (let m = 0; m < 6; m++) { c.strokeStyle = milk ? 'rgba(176,112,58,.28)' : m % 2 ? 'rgba(60,24,6,.25)' : 'rgba(255,235,200,.3)'; const ph = m * .9 + t * .12, r1 = .3 + m * .11; c.beginPath(); c.ellipse(g.x, sy, sh * r1, ey * r1, 0, ph, ph + 1 + (m % 3) * .5); c.stroke(); }
    if (flowA > .1) [-1, 1].forEach((side, si) => { for (let q = 0; q < 2; q++) { const rr = (t * 1.5 + q / 2 + si * .23) % 1; c.strokeStyle = `rgba(255,233,196,${.65 * (1 - rr) * flowA})`; c.beginPath(); c.ellipse(g.x + side * Math.min(SX, sh * .7), sy, rr * sh * .3, rr * ey * .42, 0, 0, TAU); c.stroke(); } });
    c.restore(); floes();
  }
  /** Toppings lie on the full drink's surface, in its perspective. */
  function paintTops(c: Ctx) {
    const tops = dk!.tops; if (!tops?.length || now.some((v) => v < .985)) return;
    const y = surfY(), r = halfAt(y), ey = r * flat, cream = tops.includes('cream'), up = cream ? r * .62 : 0, q = r / 26, rnd = (i: number, k = .618034, o = .13) => (o + i * k) % 1;
    const spots = (n: number, o = .1) => Array.from({ length: n }, (_, i) => { const a = TAU * rnd(i, .618, o), d = Math.sqrt(rnd(i, .414, o + .2)) * .82; return [g.x + Math.cos(a) * d * r * (cream ? .7 : 1), y + Math.sin(a) * d * ey - up * (1 - d * d) * .9]; });
    if (cream) [[.96, 0, .34], [.72, .24, .32], [.44, .46, .28], [.17, .64, .24]].forEach(([a, u, h]) => {
      const x0 = g.x - r * a, x1 = g.x + r * a, yy = y - r * u; c.beginPath(); c.moveTo(x0, yy); c.bezierCurveTo(g.x - r * a * 1.08, yy - r * h, g.x + r * a * 1.08, yy - r * h * 1.15, x1, yy); c.bezierCurveTo(g.x + r * a * .7, yy + ey * a * 1.1, g.x - r * a * .7, yy + ey * a * 1.1, x0, yy);
      const cg = c.createLinearGradient(x0, 0, x1, 0); cg.addColorStop(0, '#d9cdb9'); cg.addColorStop(.3, '#fffdf8'); cg.addColorStop(1, '#d3c5ae'); c.fillStyle = cg; c.fill();
    });
    const chip = (a: number, b: number, w: number, h: number, turn: number, col: string) => { c.save(); c.translate(a, b); c.rotate(turn); c.fillStyle = col; c.beginPath(); c.ellipse(0, 0, w * q, h * q, 0, 0, TAU); c.fill(); c.restore(); };
    for (const k of tops) {
      if (k === 'drizzle') { c.strokeStyle = '#a9641f'; c.lineWidth = 1.4 * q; c.lineCap = c.lineJoin = 'round'; c.beginPath(); for (let i = 0; i < 34; i++) { const u = i / 33 * 2 - 1; c.lineTo(g.x + u * r * .8, y - up * (1 - u * u) * .95 + Math.sin(i * 1.25) * ey * .55); } c.stroke(); }
      if (k === 'cocoa' || k === 'cinnamon') spots(60).forEach(([a, b], i) => chip(a, b, .45 + .35 * rnd(i, .3), .4, 0, k === 'cocoa' ? '#3f2216' : '#9a5a2e'));
      if (k === 'shavings') spots(13, .3).forEach(([a, b], i) => chip(a, b, 1.9, .55, -.7 + 1.4 * rnd(i, .7), '#3a2014'));
      if (k === 'nuts') spots(14, .4).forEach(([a, b], i) => chip(a, b, 1.4, .9, rnd(i, .43) - .5, i % 3 ? '#9dbb64' : '#6e8f3e'));
    }
  }
  function pourDrink(c: Ctx) {
    if (flowA <= 0) return;
    const y0 = tipY - 1, sy = surfY() + 1, in0 = Math.min(SX, halfAt(sy) - D * .06);
    [-1, 1].forEach((q, i) => rope(c, g.x + q * SX, y0, lerp(y0, sy, Math.pow(head, 1.6)), D * .1, D * .05, flowA, i * 4.1, -q * (SX - in0 + D * .02)));
  }

  /** The milk jug over the glass, its lip a little above the rim, tipped to the left; it pours while a layer rises. */
  function jug(c: Ctx) {
    const e = tip * tip * (3 - 2 * tip), lx = g.x + D * .1, ly = top - D * lerp(.66, .4, e), w = D * 1.02, h = D * 1.2;
    if (tip > .55) {
      const y1 = surfY() + 1, a = (tip - .55) / .45, w0 = D * .085 * a, w1 = D * .05 * a, st = c.createLinearGradient(lx - w0, 0, lx + w0, 0);
      st.addColorStop(0, tint(milkCol, [90, 60, 36], .35)); st.addColorStop(.45, tint(milkCol, [255, 255, 255], .35)); st.addColorStop(1, tint(milkCol, [90, 60, 36], .28));
      c.fillStyle = st; c.beginPath(); c.moveTo(lx - w0 * .3, ly); c.quadraticCurveTo(lx - w0 * 1.1, ly + D * .16, lx - D * .06 - w1 / 2 + Math.sin(t * 9) * .5, y1); c.lineTo(lx - D * .06 + w1 / 2 + Math.sin(t * 9) * .5, y1); c.quadraticCurveTo(lx + w0 * .3, ly + D * .16, lx + w0 * .9, ly); c.closePath(); c.fill();
      c.strokeStyle = 'rgba(255,255,255,.5)'; c.lineWidth = 1; const r = (t * 1.4) % 1; c.globalAlpha = a * (1 - r); c.beginPath(); c.ellipse(lx - D * .06, y1, halfAt(y1) * .5 * r, halfAt(y1) * .07 * r, 0, 0, TAU); c.stroke(); c.globalAlpha = 1;
    }
    c.save(); c.translate(lx, ly); c.rotate(-lerp(.62, 1.2, e));
    // The handle is on the far side of the lip, then the body, its rim and the dark inside.
    c.strokeStyle = '#15181a'; c.lineWidth = D * .12; c.lineCap = 'round'; c.beginPath(); c.moveTo(w * 1, h * .16); c.bezierCurveTo(w * 1.42, h * .12, w * 1.42, h * .8, w * 1.06, h * .76); c.stroke();
    c.strokeStyle = 'rgba(255,255,255,.22)'; c.lineWidth = D * .02; c.beginPath(); c.moveTo(w * 1.04, h * .12); c.bezierCurveTo(w * 1.4, h * .1, w * 1.42, h * .5, w * 1.33, h * .64); c.stroke();
    c.fillStyle = chrome(c, 0, w * 1.08, STEEL); c.beginPath(); c.moveTo(0, 0); c.quadraticCurveTo(w * .1, h * .07, w * .1, h * .2); c.bezierCurveTo(w * .08, h * .5, -w * .02, h * .62, 0, h * .92); c.quadraticCurveTo(w * .54, h * 1.06, w * 1.08, h * .92); c.bezierCurveTo(w * 1.1, h * .62, w, h * .5, w, 0); c.quadraticCurveTo(w * .55, h * .1, 0, 0); c.fill();
    const sh = c.createLinearGradient(0, h * .5, 0, h); sh.addColorStop(0, 'rgba(0,0,0,0)'); sh.addColorStop(1, 'rgba(0,0,0,.45)'); c.fillStyle = sh; c.fill();
    c.fillStyle = '#14181a'; c.beginPath(); c.moveTo(0, 0); c.quadraticCurveTo(w * .2, -h * .085, w * .56, -h * .08); c.quadraticCurveTo(w * .96, -h * .07, w, 0); c.quadraticCurveTo(w * .96, h * .07, w * .56, h * .075); c.quadraticCurveTo(w * .2, h * .07, 0, 0); c.fill();
    c.strokeStyle = '#eef1f3'; c.lineWidth = D * .022; c.stroke(); c.restore();
  }

  function drawGlass(c: Ctx, p: number) {
    if (opaque) { own!.back(c); paintDrink(c); return; }
    let f = dk ? Math.min(.74, total()) : fillOf(p), sy = levelY(f), sh = halfAt(sy) - .5, flowing = p > .08 && p < .95, wa = dark ? '255,255,255' : '70,88,104';
    c.save();
    // outer wall, then the air between the two walls
    shape(c, outer, top, g.y);
    let bg = c.createLinearGradient(g.x - topW / 2, 0, g.x + topW / 2, 0);
    bg.addColorStop(0, 'rgba(' + wa + ',.34)'); bg.addColorStop(.1, 'rgba(' + wa + ',.12)'); bg.addColorStop(.5, 'rgba(' + wa + ',.05)'); bg.addColorStop(.9, 'rgba(' + wa + ',.1)'); bg.addColorStop(1, 'rgba(' + wa + ',.3)');
    c.fillStyle = bg; c.fill();
    c.strokeStyle = 'rgba(' + wa + ',.28)'; c.lineWidth = 1; c.beginPath(); c.ellipse(g.x, top, rx, ry, 0, Math.PI, TAU); c.stroke();
    // the foot catches the coffee's colour
    c.save(); shape(c, outer, top, g.y); c.clip();
    let ft = c.createLinearGradient(0, inBot - gh * .05, 0, g.y); ft.addColorStop(0, 'rgba(' + wa + ',0)'); ft.addColorStop(1, 'rgba(' + wa + ',.4)'); c.fillStyle = ft; c.fillRect(g.x - topW, inBot - gh * .05, topW * 2, gh);
    c.fillStyle = 'rgba(226,140,60,' + (.42 * f) + ')'; c.beginPath(); c.ellipse(g.x + botW * .05, g.y - gh * .055, botW * .3, gh * .022, 0, 0, TAU); c.fill(); c.restore();

    if (dk) paintDrink(c); else if (f > .012) {
      let ey = sh * .15, crema = Math.min((inBot - sy) * .5, gh * (.05 + .115 * ss(.2, 1, p)));
      c.save(); shape(c, halfAt, sy, inBot); c.clip();
      let lg = c.createLinearGradient(0, sy, 0, inBot);
      lg.addColorStop(0, '#6a3513'); lg.addColorStop(.42, '#32160a'); lg.addColorStop(1, '#140804'); c.fillStyle = lg; c.fillRect(g.x - topW, sy, topW * 2, gh);
      // while it pours, crema tumbles down the cup and climbs back up
      if (flowing) for (let i = 0; i < 28; i++) {
        let k = (t * (.24 + (i % 5) * .045) + i * .137) % 1, xx = g.x + (i % 2 ? SX : -SX) * .9 + Math.sin(i * 2.4 + t * .4) * sh * .42;
        let yy = sy + crema + k * (inBot - sy - crema) * .92, a = Math.sin(k * Math.PI) * .3 * (1 - k);
        c.globalAlpha = a; c.fillStyle = i % 3 ? '#b9702f' : '#dba05c';
        c.beginPath(); c.ellipse(xx, yy, gh * .05 + (i % 4) * gh * .014, gh * .03 + (i % 3) * gh * .016, 0, 0, TAU); c.fill();
      }
      c.globalAlpha = 1;
      let cg = c.createLinearGradient(0, sy, 0, sy + crema * 1.5);
      cg.addColorStop(0, '#d8994f'); cg.addColorStop(.5, '#bd7634'); cg.addColorStop(.72, 'rgba(146,78,30,.75)'); cg.addColorStop(1, 'rgba(90,42,14,0)');
      c.fillStyle = cg; c.beginPath(); c.moveTo(g.x - topW, sy);
      let pts = 18; for (let j = 0; j <= pts; j++) c.lineTo(g.x - topW + topW * 2 * j / pts, sy + crema * 1.45 + noise(t * .5, j * 1.7) * gh * .012);
      c.lineTo(g.x + topW, sy); c.closePath(); c.fill();
      let sd = c.createLinearGradient(g.x - sh, 0, g.x + sh, 0);
      sd.addColorStop(0, 'rgba(8,3,1,.6)'); sd.addColorStop(.18, 'rgba(8,3,1,.06)'); sd.addColorStop(.32, 'rgba(255,205,140,.13)'); sd.addColorStop(.72, 'rgba(8,3,1,.05)'); sd.addColorStop(1, 'rgba(8,3,1,.58)');
      c.fillStyle = sd; c.fillRect(g.x - topW, sy, topW * 2, gh);
      let low = c.createRadialGradient(g.x + botW * .12, inBot, 0, g.x + botW * .12, inBot, botW * .55);
      low.addColorStop(0, 'rgba(226,130,50,.46)'); low.addColorStop(1, 'rgba(226,130,50,0)'); c.fillStyle = low; c.fillRect(g.x - topW, sy, topW * 2, gh);
      c.restore();
      // the surface
      c.save(); c.beginPath(); c.ellipse(g.x, sy, sh, ey, 0, 0, TAU); c.clip();
      let sg = c.createRadialGradient(g.x - sh * .25, sy - ey * .3, 0, g.x, sy, sh); sg.addColorStop(0, '#edbd7c'); sg.addColorStop(.6, '#cf8f49'); sg.addColorStop(1, '#a5632a');
      c.fillStyle = sg; c.fillRect(g.x - sh, sy - ey, sh * 2, ey * 2);
      c.lineWidth = Math.max(1, gh * .01); c.lineCap = 'round';
      for (let m = 0; m < 7; m++) {
        c.strokeStyle = m % 2 ? 'rgba(122,62,20,.4)' : 'rgba(252,222,170,.4)'; c.beginPath();
        let ph = m * .9 + t * .12, r1 = .24 + m * .105; c.ellipse(g.x + Math.sin(m) * sh * .08, sy, sh * r1, ey * r1, 0, ph, ph + 1.1 + (m % 3) * .55); c.stroke();
      }
      if (flowing) [-1, 1].forEach(function (side, si) { for (let q = 0; q < 2; q++) { let rr = (t * 1.5 + q / 2 + si * .23) % 1; c.strokeStyle = 'rgba(255,233,196,' + (.65 * (1 - rr)) + ')'; c.beginPath(); c.ellipse(g.x + side * SX * .9, sy, sh * rr * .4, ey * rr * .4, 0, 0, TAU); c.stroke(); } });
      c.restore();
    }
    // the inner wall
    c.strokeStyle = 'rgba(' + wa + ',' + (dark ? .3 : .38) + ')'; c.lineWidth = 1; shape(c, halfAt, top + 2, inBot, true); c.stroke();
    c.restore();
  }
  function glassFront(c: Ctx) {
    if (opaque) { own!.front(c, solid); return; }
    if (own) own.flutes(c);
    c.save(); let hi = dark ? 1 : 1.15;
    function streak(x0: number, w0: number, a: number, u0: number, u1: number) {
      let i, y, n = 16; c.beginPath();
      for (i = 0; i <= n; i++) { y = lerp(top + gh * u0, top + gh * u1, i / n); c.lineTo(g.x + outer(y) * x0, y); }
      for (i = n; i >= 0; i--) { y = lerp(top + gh * u0, top + gh * u1, i / n); c.lineTo(g.x + outer(y) * (x0 + w0), y); }
      c.closePath(); let lg = c.createLinearGradient(0, top + gh * u0, 0, top + gh * u1); lg.addColorStop(0, 'rgba(255,255,255,0)'); lg.addColorStop(.2, 'rgba(255,255,255,' + a * hi + ')'); lg.addColorStop(.7, 'rgba(255,255,255,' + a * .55 + ')'); lg.addColorStop(1, 'rgba(255,255,255,0)'); c.fillStyle = lg; c.fill();
    }
    streak(-.95, .075, .8, .06, .86); streak(-.76, .11, .32, .12, .7); streak(-.6, .03, .22, .14, .62); streak(.88, .05, .62, .08, .84); streak(.7, .035, .24, .16, .6);
    c.strokeStyle = dark ? 'rgba(255,255,255,.42)' : 'rgba(60,78,94,.46)'; c.lineWidth = 1.1; shape(c, outer, top, g.y, true); c.stroke();
    c.beginPath(); c.moveTo(g.x - outer(g.y), g.y); c.lineTo(g.x + outer(g.y), g.y); c.stroke();
    let rg = c.createLinearGradient(g.x - rx, 0, g.x + rx, 0), e = dark ? '255,255,255' : '74,92,108';
    rg.addColorStop(0, 'rgba(' + e + ',.95)'); rg.addColorStop(.3, 'rgba(' + e + ',.38)'); rg.addColorStop(.72, 'rgba(' + e + ',.52)'); rg.addColorStop(1, 'rgba(' + e + ',.9)');
    c.strokeStyle = rg; c.lineWidth = Math.max(1.5, gh * .015); c.beginPath(); c.ellipse(g.x, top, rx, ry, 0, 0, TAU); c.stroke(); c.restore();
  }

  /* ---------- coffee in the air ---------- */
  function rope(c: Ctx, x: number, y0: number, y1: number, w0: number, w1: number, amt: number, seed: number, lean: number) {
    if (y1 <= y0 || amt <= 0) return;
    let n = 22, L: number[][] = [], Rr: number[][] = [], i, y, k, xx, ww;
    for (i = 0; i <= n; i++) {
      k = i / n; y = lerp(y0, y1, k); xx = x + noise(t * 2.2 - k * 3, seed) * k * 1.6 * (gh / 150) + lean * Math.sqrt(k);
      ww = lerp(w0, w1, Math.pow(k, .45)) * amt * (1 + .13 * Math.sin(k * 21 - t * 17 + seed) * k);
      L.push([xx - ww / 2, y]); Rr.push([xx + ww / 2, y]);
    }
    let gr = c.createLinearGradient(x - w0 / 2, 0, x + w0 / 2, 0); gr.addColorStop(0, '#4a210b'); gr.addColorStop(.3, '#a65f25'); gr.addColorStop(.52, '#e0a45c'); gr.addColorStop(.75, '#99551f'); gr.addColorStop(1, '#3d1a08');
    c.save(); c.beginPath(); L.forEach(function (p, i) { i ? c.lineTo(p[0], p[1]) : c.moveTo(p[0], p[1]); }); Rr.reverse().forEach(function (p) { c.lineTo(p[0], p[1]); }); c.closePath(); c.fillStyle = gr; c.fill(); c.clip();
    for (i = 0; i < 9; i++) { k = (t * 1.9 + i / 9 + seed) % 1; y = y0 + k * k * (y1 - y0); c.fillStyle = i % 2 ? 'rgba(255,226,176,.55)' : 'rgba(60,24,6,.45)'; c.beginPath(); c.ellipse(x + lean * k + Math.sin(i * 3) * w1 * .3, y, w1 * .22, 5 + k * 12, 0, 0, TAU); c.fill(); }
    c.restore();
  }
  function drop(c: Ctx, x: number, y: number, r: number) {
    let gr = c.createRadialGradient(x - r * .3, y - r * .2, 0, x, y, r * 1.2); gr.addColorStop(0, '#d89a55'); gr.addColorStop(.5, '#8a4a1a'); gr.addColorStop(1, '#371607');
    c.fillStyle = gr; c.beginPath(); c.moveTo(x, y - r * 1.9); c.bezierCurveTo(x + r * .35, y - r, x + r, y - r * .5, x + r, y + r * .1); c.arc(x, y + r * .1, r, 0, Math.PI); c.bezierCurveTo(x - r, y - r * .5, x - r * .35, y - r, x, y - r * 1.9); c.fill();
  }

  /* ---------- the Luxe's own group, seen from the front as on the machine:
     drum and lock collar, portafilter body, the round end of the handle, two spouts under it.
     Proportions measured on Ninja's front photo of the ES601EU, in units of the handle cap's width (D). ---------- */
  let groupL: [HTMLCanvasElement, Ctx] | null = null;
  function group(c: Ctx) {
    if (!groupL) { groupL = layer(W, H, DPR); paintGroup(groupL[1]); }
    c.drawImage(groupL[0], 0, 0, W, H);
  }
  const STEEL: Stops = [[0, '#6b747a'], [.1, '#e9ecee'], [.24, '#b2babf'], [.4, '#6a7278'], [.56, '#c3c9cd'], [.72, '#f3f5f6'], [.86, '#8d959b'], [1, '#434a4f']];
  function chrome(c: Ctx, x0: number, x1: number, stops: Stops) { let q = c.createLinearGradient(x0, 0, x1, 0); stops.forEach(function (k) { q.addColorStop(k[0], k[1]); }); return q; }
  let DRUM: Stops = [[0, '#2d3136'], [.05, '#8e959b'], [.13, '#e9ecee'], [.22, '#f7f8f9'], [.27, '#7f868c'], [.33, '#4d5359'], [.4, '#aab0b5'], [.5, '#dfe3e5'], [.62, '#b4babf'], [.7, '#666d73'], [.78, '#d3d7da'], [.88, '#f3f5f6'], [.95, '#8b9298'], [1, '#2b2f33']];
  function paintGroup(c: Ctx) {
    let x = g.x, cy = tipY - D * .52, R0 = D / 2, cb = cy - D * .4, bandH = D * .33, i;
    function drum(hw: number, y0: number, y1: number, e: number, stops: Stops) { c.fillStyle = chrome(c, x - hw, x + hw, stops); c.beginPath(); c.moveTo(x - hw, y0); c.lineTo(x + hw, y0); c.lineTo(x + hw, y1); c.ellipse(x, y1, hw, e, 0, 0, Math.PI); c.closePath(); c.fill(); }
    // portafilter body under the collar, with the shadow the collar throws on it
    drum(D * .66, cb - 4, cy + D * .2, D * .035, [[0, '#24282c'], [.07, '#747b81'], [.14, '#e4e7e9'], [.22, '#aeb4b9'], [.3, '#4c5257'], [.7, '#3d4348'], [.8, '#c4c9cd'], [.88, '#eff1f2'], [.94, '#80878d'], [1, '#1f2326']]);
    let sh = c.createLinearGradient(0, cb, 0, cb + D * .3); sh.addColorStop(0, 'rgba(6,8,10,.7)'); sh.addColorStop(1, 'rgba(6,8,10,0)'); c.fillStyle = sh; c.fillRect(x - D * .66, cb, D * 1.32, D * .3);
    // the drum runs up into the machine; the lock collar is the wider band
    drum(D * 1.07, -4, cb - bandH + 2, D * .03, DRUM);
    let dn = c.createLinearGradient(0, 0, 0, Math.max(10, cb - bandH)); dn.addColorStop(0, 'rgba(8,10,12,.62)'); dn.addColorStop(1, 'rgba(8,10,12,0)'); c.fillStyle = dn; c.fillRect(x - D * 1.07, 0, D * 2.14, Math.max(10, cb - bandH));
    drum(D * 1.25, cb - bandH, cb, D * .035, DRUM);
    c.strokeStyle = 'rgba(20,24,28,.75)'; c.lineWidth = Math.max(1, D * .014); c.beginPath(); c.ellipse(x, cb - bandH + D * .05, D * 1.25, D * .035, 0, 0, Math.PI); c.stroke();
    c.strokeStyle = 'rgba(255,255,255,.75)'; c.lineWidth = 1; c.beginPath(); c.ellipse(x, cb - bandH + D * .068, D * 1.25, D * .035, 0, 0, Math.PI); c.stroke();
    c.strokeStyle = 'rgba(255,255,255,.35)'; c.beginPath(); c.ellipse(x, cb - 1, D * 1.25, D * .035, 0, 0, Math.PI); c.stroke();
    // the red dot of the insert mark
    c.fillStyle = '#15181b'; c.beginPath(); c.moveTo(x - D * 1.13, cb - D * .19); c.lineTo(x - D * .9, cb - D * .185); c.lineTo(x - D * .93, cb + D * .012); c.lineTo(x - D * 1.13, cb - D * .002); c.closePath(); c.fill();
    c.fillStyle = '#e0442c'; c.beginPath(); c.arc(x - D * 1.03, cb - D * .045, D * .022, 0, TAU); c.fill();
    // the two spouts: one casting that flares into an ear on each side
    function ear(q: number) {
      c.beginPath(); c.moveTo(x, tipY - D * .2); c.lineTo(x + q * D * .5, tipY - D * .22);
      c.bezierCurveTo(x + q * D * .5, tipY - D * .16, x + q * D * .475, tipY - D * .13, x + q * D * .485, tipY - D * .09);
      c.bezierCurveTo(x + q * D * .5, tipY - D * .02, x + q * D * .42, tipY + D * .012, x + q * D * .35, tipY + D * .004);
      c.bezierCurveTo(x + q * D * .27, tipY - D * .005, x + q * D * .24, tipY - D * .075, x + q * D * .1, tipY - D * .085); c.lineTo(x, tipY - D * .085); c.closePath();
    }
    [-1, 1].forEach(function (q) {
      let e0 = x + q * D * .22, e1 = x + q * D * .5, eg = c.createLinearGradient(e0, 0, e1, 0); ([[0, '#5b6167'], [.3, '#cfd4d7'], [.5, '#ffffff'], [.68, '#a4abb0'], [.85, '#e6e9eb'], [1, '#596066']] as Stops).forEach(function (k) { eg.addColorStop(k[0], k[1]); });
      ear(q); c.fillStyle = eg; c.fill(); c.strokeStyle = 'rgba(18,22,26,.55)'; c.lineWidth = 1; c.stroke();
      c.fillStyle = '#1c0d05'; c.beginPath(); c.ellipse(x + q * SX, tipY - D * .004, D * .062, D * .016, q * .06, 0, TAU); c.fill();
    });
    // the round end of the handle, spun steel
    c.save(); c.shadowColor = 'rgba(0,0,0,.55)'; c.shadowBlur = D * .1 * DPR; c.shadowOffsetY = D * .04 * DPR; c.fillStyle = '#2a2e32'; c.beginPath(); c.arc(x, cy, R0, 0, TAU); c.fill(); c.restore();
    let rim = c.createLinearGradient(x - R0, cy - R0, x + R0, cy + R0); ([[0, '#ffffff'], [.3, '#9aa1a7'], [.5, '#e9ecee'], [.72, '#6d747a'], [1, '#2c3035']] as Stops).forEach(function (k) { rim.addColorStop(k[0], k[1]); });
    c.fillStyle = rim; c.beginPath(); c.arc(x, cy, R0 * .985, 0, TAU); c.fill();
    c.fillStyle = '#8b9298'; c.beginPath(); c.arc(x, cy, R0 * .93, 0, TAU); c.fill();
    let face = c.createConicGradient ? c.createConicGradient(-.5, x, cy) : null;
    if (face) { ([[0, '#b9bfc4'], [.08, '#f4f6f7'], [.17, '#a7aeb4'], [.3, '#c9ced2'], [.38, '#9aa1a7'], [.5, '#b9bfc4'], [.58, '#f4f6f7'], [.67, '#a7aeb4'], [.8, '#d0d5d8'], [.88, '#9aa1a7'], [1, '#b9bfc4']] as Stops).forEach(function (k) { face.addColorStop(k[0], k[1]); }); c.fillStyle = face; c.beginPath(); c.arc(x, cy, R0 * .92, 0, TAU); c.fill(); }
    for (i = 0; i < R0 * .9; i += 1.6) { c.strokeStyle = (Math.round(i / 1.6) % 2) ? 'rgba(255,255,255,.2)' : 'rgba(40,48,56,.13)'; c.lineWidth = .8; c.beginPath(); c.arc(x, cy, i + .4, 0, TAU); c.stroke(); }
    c.strokeStyle = 'rgba(30,36,42,.4)'; c.lineWidth = 1; c.beginPath(); c.arc(x, cy, R0 * .925, 0, TAU); c.stroke();
  }
  function pour(c: Ctx, p: number) {
    let a = ss(.03, .1, p) * (1 - ss(.92, .985, p)), sy = levelY(fillOf(p)) + 1, y0 = tipY - 1;
    // near the bottom the bowl is narrower than the spouts: the coffee lands on the wall and runs down it
    let yw = top; while (yw < inBot && halfAt(yw) > SX * .95) yw += 1;
    let wallRun = sy > yw + 1 ? ss(.08, .11, p) * a : 0; if (sy > yw) sy = yw;
    if (wallRun > 0) [-1, 1].forEach(function (q) {
      let y1 = levelY(fillOf(p)) + 2, n = 14, i, y; c.save(); c.globalAlpha = wallRun; c.lineCap = 'round'; c.lineJoin = 'round';
      ([['#6b3413', .062], ['#c98743', .026]] as [string, number][]).forEach(function (k) { c.strokeStyle = k[0]; c.lineWidth = D * k[1]; c.beginPath(); for (i = 0; i <= n; i++) { y = lerp(yw - D * .03, y1, i / n); c.lineTo(g.x + q * Math.min(SX * .95, halfAt(y) - D * .025), y); } c.stroke(); }); c.restore();
    });
    let end = p < .09 ? lerp(y0, sy, Math.pow(ss(.03, .09, p), 1.6)) : sy;
    [-1, 1].forEach(function (q, i) { rope(c, g.x + q * SX, y0, end, D * .1, D * .05, a, i * 4.1, -q * D * .035); });
    if (p < .03 || p >= .95) {
      let k = (t % 4.2) / 4.2, r = D * .034 * ss(0, .6, k), x = g.x - SX;
      if (k < .8) drop(c, x, y0 + r * 1.6, r); else { let z = (k - .8) / .2; if (z < .75) drop(c, x, y0 + z * z * 1.8 * (sy - y0), D * .03); else if (p > .5) { c.strokeStyle = 'rgba(255,226,180,' + (1 - z) * 2.6 + ')'; c.lineWidth = 1; c.beginPath(); c.ellipse(x, sy, (z - .75) * D * .8, (z - .75) * D * .13, 0, 0, TAU); c.stroke(); } }
    }
  }

  /* ---------- steam ---------- */
  let puffs: { k: number; x: number; s: number; w: number }[] = []; for (let i = 0; i < 15; i++) puffs.push({ k: i / 15, x: (R() - .5) * .8, s: .7 + R() * .6, w: R() * 6 });
  function steam(c: Ctx, dt: number, amt: number) {
    let y0 = dk ? surfY() : levelY(fillOf(pull.p)); c.save(); if (dark) c.globalCompositeOperation = 'screen';
    puffs.forEach(function (q) {
      q.k += dt * .13 * q.s; if (q.k > 1) { q.k = 0; q.x = (R() - .5) * .8; }
      let k = q.k, size = gh * (.2 + k * .62), y = y0 - k * gh * 1.5, x = g.x + q.x * rx + Math.sin(k * 5 + q.w + t * .5) * gh * .1 * k + wind * k * k * gh * .5;
      c.globalAlpha = Math.sin(Math.pow(k, .6) * Math.PI) * (dark ? .17 : .5) * amt; c.drawImage(puffSprite, x - size * .36, y - size * .75, size * .72, size * 1.5);
    }); c.restore();
  }

  /* ---------- snow ---------- */
  interface Flake { x: number; y: number; z: number; p: number; v: number; m: number }
  let flakes: Flake[] = [], bits: { x: number; y: number; vx: number; vy: number; s: number; a: number }[] = [], capH: Float32Array | null = null, SEG = 3;
  function newFlake(f: Flake, any?: boolean) { f.x = R() * (W + 160) - 80; f.y = any ? R() * H : -14; f.m = 0; f.p = R() * 9; f.v = lerp(17, 62, f.z) * (.8 + R() * .4); return f; }
  if (snowy) for (let i = 0; i < Math.min(420, Math.round(W * H / 1150)); i++) flakes.push(newFlake({ x: 0, y: 0, z: Math.pow(R(), 1.7), p: 0, v: 0, m: 0 }, true));
  function capRect() { return o.button ? o.button() : null; }
  function snowStep(dt: number) {
    let cr = capRect(), n: number;
    if (cr) { n = Math.ceil(cr.w / SEG) + 1; if (!capH || capH.length !== n) { capH = new Float32Array(n); for (let i = 0; i < n; i++) capH[i] = 1.5 + 1.6 * Math.max(0, noise(i * .11, 3)); } }
    let heap = capH;
    flakes.forEach(function (f) {
      let y0 = f.y; f.y += f.v * dt; f.x += (wind * lerp(26, 120, f.z) + Math.sin(t * .9 + f.p) * lerp(4, 12, f.z)) * dt;
      // warm air above the cup lifts flakes and melts them
      let dx = f.x - g.x, near = Math.abs(dx) < gh * .5 && f.y > top - gh * 1.1 && f.y < top + 6;
      if (near) { f.m = f.m + dt * 1.6; f.x += (dx > 0 ? 1 : -1) * 16 * dt; if (f.m > 1) { f.m = 0; newFlake(f); return; } } else f.m = 0;
      if (cr && heap && f.z > .3 && f.x > cr.x + 14 && f.x < cr.x + cr.w - 14) { let idx = Math.round((f.x - cr.x) / SEG), ty = cr.y - heap[idx]!; if (y0 <= ty && f.y >= ty) { for (let k = -4; k <= 4; k++) if (heap[idx + k] !== undefined) heap[idx + k] = Math.min(9, heap[idx + k]! + .34 * Math.exp(-k * k / 7)); newFlake(f); return; } }
      let land = G.ground + f.z * (H - G.ground) * .9; if (f.y > Math.min(land, H + 10) || f.x < -90 || f.x > W + 90) newFlake(f);
    });
    bits = bits.filter(function (b) { b.vy += 420 * dt; b.x += b.vx * dt; b.y += b.vy * dt; b.a -= dt * .9; return b.a > 0 && b.y < H + 10; });
  }
  // the snow thins out where there are words to read
  function hush(f: Flake) { let q = o.quiet; if (!q) return 1; let d = Math.max(q.x - f.x, f.x - q.x - q.w, q.y - f.y, f.y - q.y - q.h); return lerp(.1, 1, ss(-6, 26, d)); }
  function drawFlakes(c: Ctx, lo: number, hi: number) { flakes.forEach(function (f) { if (f.z < lo || f.z >= hi) return; let big = f.z > .86, s = big ? lerp(9, 17, (f.z - .86) / .14) : lerp(1.7, 5.2, f.z); c.globalAlpha = (big ? .42 : lerp(.45, .95, f.z)) * (1 - f.m) * hush(f); c.drawImage(big ? flakeSoft : flakeSharp, f.x - s / 2, f.y - s / 2, s, s); }); c.globalAlpha = 1; }
  function drawCap(c: Ctx) {
    let cr = capRect(); if (!cr || !capH) return; let heap = capH, box = cr, n = heap.length, r = box.h / 2;
    function edge(i: number): [number, number, number] { let x = Math.min(i * SEG, box.w), d = Math.min(x, box.w - x); return [box.x + x, box.y + (d < r ? r - Math.sqrt(Math.max(0, r * r - (r - d) * (r - d))) : 0), ss(r * .3, r * 1.05, d)]; }
    c.save(); c.beginPath(); let e: [number, number, number];
    for (let i = 0; i < n; i++) { e = edge(i); if (e[2] <= 0) continue; c.lineTo(e[0], e[1] - heap[i]! * e[2]); }
    for (let i = n - 1; i >= 0; i--) { e = edge(i); if (e[2] <= 0) continue; c.lineTo(e[0], e[1] + (1.6 + 1.7 * Math.max(0, noise(i * .13, 8)) + heap[i]! * .22) * e[2]); }
    c.closePath(); let sg = c.createLinearGradient(0, box.y - 9, 0, box.y + 6); sg.addColorStop(0, '#ffffff'); sg.addColorStop(.6, dark ? '#e6edf3' : '#f4f8fb'); sg.addColorStop(1, '#b9c7d3');
    c.shadowColor = 'rgba(10,20,30,.35)'; c.shadowBlur = 3; c.shadowOffsetY = 1.5; c.fillStyle = sg; c.fill(); c.restore();
  }

  /* ---------- backdrops, drawn once ---------- */
  let bgL = layer(bare ? 1 : W, bare ? 1 : H, DPR), groundL = layer(bare ? 1 : W, bare ? 1 : H, DPR);
  if (!bare) (function () {
    let c = bgL[1], gr: CanvasGradient;
    if (snowy) {
      gr = c.createLinearGradient(0, 0, 0, G.ground + 20);
      ((dark ? [[0, '#0f1418'], [.5, '#1b242b'], [1, '#33414c']] : [[0, '#b4c1cc'], [.55, '#cdd7df'], [1, '#e6ecf0']]) as Stops).forEach(function (q) { gr.addColorStop(q[0], q[1]); }); c.fillStyle = gr; c.fillRect(0, 0, W, H);
      function ridge(y: number, hgt: number, col: string, n: number, blur: number, seed: number) {
        let r = rng(seed), l = layer(W, H, 1), k = l[1]; k.fillStyle = col; k.fillRect(0, y - 2, W, H);
        for (let i = 0; i < n; i++) { let x = (i + r()) / n * (W + 60) - 30, h = hgt * (.5 + r() * .7), w = h * .4, yb = y + 6; for (let s = 0; s < 5; s++) { let a = yb - h + h * s * .17, b = a + h * .32, ww = w * (.24 + s * .19); k.beginPath(); k.moveTo(x, a); k.quadraticCurveTo(x + ww * .25, b - h * .05, x + ww, b); k.lineTo(x - ww, b); k.quadraticCurveTo(x - ww * .25, b - h * .05, x, a); k.fill(); } }
        c.save(); c.filter = 'blur(' + blur + 'px)'; c.drawImage(l[0], 0, 0, W, H); c.restore();
      }
      ridge(G.ground - 14, H * .2, dark ? '#2a3640' : '#b9c6d0', Math.round(W / 26), 2.4, 11);
      ridge(G.ground + 2, H * .3, dark ? '#1a242b' : '#9dadba', Math.round(W / 52), 1.4, 29);
      // two lit windows far off
      ([[.09, -20], [.115, -20], [.63, -12]] as [number, number][]).forEach(function (q) { let X = W * q[0], Y = G.ground + q[1], z = c.createRadialGradient(X, Y, 0, X, Y, 20); z.addColorStop(0, 'rgba(240,178,96,' + (dark ? .75 : .4) + ')'); z.addColorStop(.18, 'rgba(240,178,96,' + (dark ? .4 : .2) + ')'); z.addColorStop(1, 'rgba(240,178,96,0)'); c.fillStyle = z; c.fillRect(X - 20, Y - 20, 40, 40); });
    } else {
      gr = c.createRadialGradient(W * .72, -H * .1, 0, W * .72, -H * .1, Math.max(W, H)); ((dark ? [[0, '#30353a'], [.46, '#171a1d'], [1, '#0c0e10']] : [[0, '#ffffff'], [.48, '#eceef0'], [1, '#d6dbdf']]) as Stops).forEach(function (q) { gr.addColorStop(q[0], q[1]); }); c.fillStyle = gr; c.fillRect(0, 0, W, H);
      gr = c.createRadialGradient(g.x, g.y - gh * .4, 0, g.x, g.y - gh * .4, gh * 1.7); gr.addColorStop(0, dark ? 'rgba(232,160,84,.3)' : 'rgba(232,160,84,.32)'); gr.addColorStop(1, 'rgba(232,160,84,0)'); c.fillStyle = gr; c.fillRect(0, 0, W, H);
    }
    c = groundL[1];
    if (snowy) {
      [
        { y: G.ground, k: 1.4, from: dark ? '#9db0be' : '#ffffff', to: dark ? '#7d909e' : '#d3dde5', a: 5, f: .008 },
        { y: G.ground + (H - G.ground) * .3, k: 3, from: dark ? '#ccd9e3' : '#ffffff', to: dark ? '#98abb9' : '#c9d5de', a: 8, f: .0062 },
      ].forEach(function (d) {
        let y = d.y; c.beginPath(); c.moveTo(0, H); for (let x = 0; x <= W + 6; x += 6) c.lineTo(x, y + Math.sin(x * d.f + d.k) * d.a + Math.sin(x * d.f * 2.6 + d.k * 2) * d.a * .35); c.lineTo(W, H); c.closePath(); let z = c.createLinearGradient(0, y - 8, 0, H); z.addColorStop(0, d.from); z.addColorStop(.16, d.from); z.addColorStop(1, d.to); c.fillStyle = z; c.fill();
      });
    } else {
      let y = G.ground, z = c.createLinearGradient(0, y, 0, H); z.addColorStop(0, dark ? 'rgba(255,255,255,.1)' : 'rgba(255,255,255,.95)'); z.addColorStop(.12, dark ? 'rgba(255,255,255,.045)' : 'rgba(238,241,243,.9)'); z.addColorStop(1, dark ? 'rgba(0,0,0,.35)' : 'rgba(202,209,215,.9)'); c.fillStyle = z; c.fillRect(0, y, W, H - y); c.fillStyle = dark ? 'rgba(255,255,255,.22)' : 'rgba(60,76,90,.2)'; c.fillRect(0, y, W, 1);
    }
  })();
  function glassGround(c: Ctx, p: number) {
    let f = opaque ? 0 : fillOf(p) / .74; c.save(); // no light comes through a cup
    if (snowy) {
      // warm light through the coffee, and the hollow the glass has melted for itself
      let q = c.createRadialGradient(0, 0, 0, 0, 0, 1); q.addColorStop(0, 'rgba(255,170,80,' + (dark ? .3 + .42 * f : .14 + .24 * f) + ')'); q.addColorStop(.4, 'rgba(250,160,72,' + (dark ? .14 + .16 * f : .06 + .08 * f) + ')'); q.addColorStop(1, 'rgba(250,160,72,0)');
      c.save(); c.translate(g.x, g.y); c.scale(gh * 1.55, gh * .34); c.fillStyle = q; c.fillRect(-1, -1, 2, 2); c.restore();
      let hl = c.createRadialGradient(0, 0, .45, 0, 0, 1), hc = dark ? '34,42,50' : '96,114,130'; hl.addColorStop(0, 'rgba(' + hc + ',.62)'); hl.addColorStop(1, 'rgba(' + hc + ',0)'); c.save(); c.translate(g.x, g.y - 1); c.scale(botW * .78, botW * .16); c.fillStyle = hl; c.fillRect(-1, -1, 2, 2); c.restore();
    } else {
      let sh = c.createRadialGradient(0, 0, 0, 0, 0, 1); sh.addColorStop(0, 'rgba(0,0,0,' + (dark ? .75 : .34) + ')'); sh.addColorStop(1, 'rgba(0,0,0,0)'); c.save(); c.translate(g.x, g.y); c.scale(botW * .95, botW * .15); c.fillStyle = sh; c.fillRect(-1, -1, 2, 2); c.restore();
      if (f > .02) { let a = c.createRadialGradient(0, 0, 0, 0, 0, 1); a.addColorStop(0, 'rgba(236,150,66,' + .5 * f + ')'); a.addColorStop(1, 'rgba(236,150,66,0)'); c.save(); c.translate(g.x + botW * .34, g.y + 8); c.scale(botW * .9, botW * .14); c.fillStyle = a; c.fillRect(-1, -1, 2, 2); c.restore(); }
    }
    c.restore();
  }
  function snowLip(c: Ctx) { // snow in front of the base, so the glass sits in it
    c.save(); let z = c.createLinearGradient(0, g.y - 3, 0, g.y + gh * .13); z.addColorStop(0, dark ? '#e6dccf' : '#ffffff'); z.addColorStop(1, dark ? 'rgba(170,184,196,0)' : 'rgba(228,235,240,0)'); c.fillStyle = z; c.beginPath(); c.moveTo(g.x - botW * .95, g.y + gh * .12);
    for (let i = 0; i <= 20; i++) { let u = i / 20 * 2 - 1; c.lineTo(g.x + u * botW * .95, g.y + 2 - Math.cos(u * 2.2) * gh * .02 + Math.sin(u * 9) * 1.4 + Math.abs(u) * gh * .055); } c.lineTo(g.x + botW * .95, g.y + gh * .12); c.closePath(); c.fill(); c.restore();
  }

  function frame(dt: number) {
    t += dt; gustV *= Math.pow(.25, dt); wind = .25 * noise(t * .25, 2) + gustV;
    if (pull.on) { pull.p = Math.min(1, pull.p + dt / pull.dur); if (pull.p >= 1) pull.on = false; }
    if (dk) { drinkStep(dt); pull.p = total(); }
    let p = pull.p, hot = dk ? (dk.hot && (o.hand !== 'glass' || dk.layers.length < 2 || now.filter((v) => v > .1).length > 1) ? ss(.1, .5, total()) : 0) : ss(.12, .7, p);
    B.clearRect(0, 0, W, H);
    if (o.rig) { group(B); return; }
    if (bare) { glassGround(B, p); drawGlass(B, p); paintTops(B); glassFront(B); return; }
    F.clearRect(0, 0, W, H); B.drawImage(bgL[0], 0, 0, W, H);
    if (snowy) { snowStep(dt); drawFlakes(B, 0, .34); }
    B.drawImage(groundL[0], 0, 0, W, H);
    const come = dk ? Math.min(1, self / .42) : 1, inn = 1 - Math.pow(1 - come, 4);
    // another drink: its glass slides in under the spouts
    if (come < 1) { B.save(); B.globalAlpha = inn; B.translate((1 - inn) * gh * .9, 0); }
    if (o.away?.(!dk || now.every((v) => v > .99) && flowA < .02)) { group(B); steam(B, dt, hot); return; }
    glassGround(B, p); drawGlass(B, p); if (dk) paintTops(B); if (come < 1) glassFront(B), B.restore();
    if (o.hand) { if (o.hand === 'jug') jug(B); } else { if (dk) pourDrink(B); else pour(B, p); group(B); }
    if (come >= 1) glassFront(B); if (snowy) snowLip(B); steam(B, dt, hot);
    if (snowy) { drawFlakes(B, .34, 1.1); drawCap(F); bits.forEach(function (b) { F.globalAlpha = Math.min(1, b.a * 1.6); F.drawImage(flakeSharp, b.x - b.s / 2, b.y - b.s / 2, b.s, b.s); }); F.globalAlpha = 1; }
  }
  function loop(ts: number) { raf = requestAnimationFrame(loop); if (!last) last = ts; let dt = Math.min(.05, (ts - last) / 1000); last = ts; frame(dt); }

  return {
    start: function () { if (!raf) { frame(.001); last = 0; raf = requestAnimationFrame(loop); } },
    stop: function () { cancelAnimationFrame(raf); raf = 0; },
    pour: function () { pull.p = 0; pull.on = true; },
    // Reduced motion: the finished cup, nothing moving.
    still: function () { pull.p = 1; pull.on = false; if (dk) { self = 99; now = o.live ? o.live().fills.slice() : dk.layers.map(() => 1); } frame(.001); },
    gust: function () { gustV = clamp(gustV + 1.6, -3, 3); },
    // The snow slides off the button.
    shake: function () {
      let cr = capRect(); if (!cr || !capH) return;
      for (let i = 4; i < capH.length - 4; i++) { if (capH[i]! > 1.2) bits.push({ x: cr.x + i * SEG, y: cr.y - 2, vx: (R() - .5) * 60, vy: -40 - R() * 70, s: 2 + R() * 4, a: 1 }); capH[i] = .4; }
    },
  };
}
