// The cups a drink can be served in, besides the double-walled glass of coffeescene.ts. Same painter, same light: the scene asks for the
// outline and hands over the two moments of painting, behind the drink and in front of it. The phone's twin will be ui/components/Cups.kt.
import { POTS, potLook, wrap, type Pot } from './pots';

type Ctx = CanvasRenderingContext2D;
type Stops = [number, string][];

export const CUPS = ['glass', 'cafe', 'porcelain', 'drip', 'dusk', 'bubble', 'lagoon', 'mint', 'celadon', 'stoneware', 'speckled', 'ribbed', 'fluted', 'terracotta', 'twotone', 'dipped', 'paper', 'steel'] as const;
export type Cup = (typeof CUPS)[number];
export type Vessel = 'cup' | 'mug' | 'tall' | 'tumbler';

interface Look {
  /** Height (times the glass's) and width in heights, for each kind of drink. */
  size: Record<Vessel, [number, number]>;
  /** Thickness of the wall and of the floor, in half widths and heights. */
  wall: number; floor: number;
  /** Half the depth of the rim, in half widths: how far from above the cup is seen. */
  deep: number;
  /** What stands out at the sides, in widths of the cup: handle at the right, saucer on both. */
  side: number;
}
const LOOKS: Record<Exclude<Cup, 'glass' | Pot>, Look> = {
  cafe: { size: { cup: [1.04, .94], mug: [1.02, .8], tall: [1, .64], tumbler: [1, .7] }, wall: .07, floor: .09, deep: .13, side: 0 },
  porcelain: { size: { cup: [.86, 1.36], mug: [.84, 1.2], tall: [.8, 1.12], tumbler: [.8, 1.12] }, wall: .06, floor: .15, deep: .19, side: .22 },
  stoneware: { size: { cup: [.92, 1.12], mug: [.92, 1], tall: [.86, .92], tumbler: [.88, .92] }, wall: .09, floor: .08, deep: .19, side: .24 },
  paper: { size: { cup: [1.08, .9], mug: [1.1, .76], tall: [1.04, .66], tumbler: [1.04, .68] }, wall: .035, floor: .04, deep: .17, side: 0 },
  steel: { size: { cup: [1, 1], mug: [1, .84], tall: [.98, .68], tumbler: [.98, .72] }, wall: .07, floor: .07, deep: .18, side: 0 },
};
for (const k of POTS) { const p = potLook(k)!; (LOOKS as Record<string, Look>)[k] = { size: p.size, wall: p.wall, floor: .08, deep: p.deep, side: p.handle ? .24 : 0 }; }
export const cupLook = (k: Cup | undefined): Look | null => (k && k !== 'glass' ? (LOOKS as Record<string, Look>)[k] : null);
/** You see through it all the time; the others only while something is poured in. */
export const seeThrough = (k: Cup | undefined) => !k || k === 'glass' || k === 'cafe';

/** Half the width at [u], 0 at the rim to 1 at the foot, in halves of the rim. [belly]: how square the glass is, 3.6 (a bowl) to 9. */
export function outline(k: Cup, u: number, belly = 3.6): number {
  if (k === 'glass') return Math.pow(1 - Math.pow(.935 * u, belly), 1 / 2.3) * (.96 + .055 * Math.sin(Math.PI * Math.min(1, u * 1.5)));
  const pot = potLook(k); if (pot) return pot.out(u);
  const corner = (r: number) => (u <= 1 - r ? 0 : 1 - Math.sqrt(1 - Math.pow((u - 1 + r) / r * .86, 2)));
  if (k === 'cafe') return 1 - .2 * u - .05 * corner(.06);
  if (k === 'porcelain') return Math.max(Math.pow(1 - Math.pow(.955 * u, 3.1), 1 / 1.75), u > .93 ? .5 : 0);
  if (k === 'stoneware') return 1 + .035 * Math.sin(Math.PI * u) - .22 * corner(.17);
  if (k === 'paper') return 1 - .27 * u;
  return 1 - .1 * u - .12 * corner(.14);
}

const lerp = (a: number, b: number, t: number) => a + (b - a) * t;
function across(c: Ctx, x0: number, x1: number, stops: Stops) { const q = c.createLinearGradient(x0, 0, x1, 0); stops.forEach((s) => q.addColorStop(s[0], s[1])); return q; }

const BODY: Record<string, Stops> = {
  porcelain: [[0, '#a9a49c'], [.07, '#d9d4cb'], [.26, '#fffdf9'], [.42, '#f7f3ec'], [.72, '#dcd6cc'], [.92, '#b0aaa0'], [1, '#c4beb4']],
  stoneware: [[0, '#2c3b3b'], [.08, '#4a6161'], [.27, '#8ea39d'], [.42, '#6f8782'], [.74, '#465d5c'], [.93, '#293837'], [1, '#3a4c4b']],
  clay: [[0, '#6e4a33'], [.1, '#97694a'], [.28, '#c99a74'], [.5, '#ab7b57'], [.8, '#835b3f'], [1, '#5e3f2b']],
  paper: [[0, '#b5afa4'], [.08, '#ddd8cd'], [.27, '#fdfbf6'], [.45, '#f2eee5'], [.76, '#d3cdc0'], [.94, '#aaa498'], [1, '#bdb7ab']],
  kraft: [[0, '#64452b'], [.08, '#8a6340'], [.27, '#c0905f'], [.45, '#a97b4f'], [.78, '#80593a'], [1, '#553a24']],
  steel: [[0, '#4d555b'], [.08, '#8d969c'], [.24, '#eef1f2'], [.36, '#cfd5d8'], [.6, '#9aa2a8'], [.8, '#7a8389'], [.93, '#a9b1b6'], [1, '#596168']],
};
const RIM: Record<string, [string, string]> = { porcelain: ['#ffffff', '#cfc9be'], stoneware: ['#a5785a', '#6d4b36'], paper: ['#fffefa', '#c9c3b6'], steel: ['#fafbfc', '#8b949a'] };
const INSIDE: Record<string, [string, string]> = { porcelain: ['#b9b2a6', '#f4f0e8'], stoneware: ['#31403f', '#7c918c'], paper: ['#a8a195', '#ece7dc'], steel: ['#4a5258', '#b9c0c5'] };

export interface CupFrame {
  kind: Cup; x: number; y: number; h: number; w: number; dark: boolean;
  /** While one cup turns into another: the outline and rim between the two, and how far the handle and saucer are out. */
  shape?: { out: (u: number) => number; deep: number; wall: number }; grow?: number;
}

export function cupPainter(f: CupFrame) {
  const { kind, x, y, h, w, dark } = f, look = cupLook(kind)!, pot = potLook(kind), top = y - h, half = w / 2, rx = half, ry = rx * (f.shape?.deep ?? look.deep), thick = f.shape?.wall ?? look.wall, grow = f.grow ?? 1;
  const at = (u: number) => half * (f.shape ? f.shape.out(u) : outline(kind, u)), bend = ry * .62;
  /** The part of the body from [a] to [b] (0 rim, 1 foot), its edges bent like the rim is. */
  function band(c: Ctx, a: number, b: number) {
    const n = pot || f.shape ? 60 : 26, ea = lerp(ry, bend, a), eb = lerp(ry, bend, b), ya = top + h * a, yb = b === 1 ? y - eb : top + h * b; c.beginPath();
    c.ellipse(x, ya, at(a), ea, 0, Math.PI, 0, true);
    for (let i = 1; i <= n; i++) { const k = Math.sin(i / n * Math.PI / 2); c.lineTo(x + at(lerp(a, b, k)), lerp(ya, yb, k)); }
    c.ellipse(x, yb, at(b), eb, 0, 0, Math.PI);
    for (let i = n; i >= 1; i--) { const k = Math.sin(i / n * Math.PI / 2); c.lineTo(x - at(lerp(a, b, k)), lerp(ya, yb, k)); }
    c.closePath();
  }
  const fill = (c: Ctx, k: string) => { c.fillStyle = across(c, x - half, x + half, BODY[k]); c.fill(); };

  function handle(c: Ctx) {
    if (pot) { potHandle(c); return; }
    if ((kind !== 'porcelain' && kind !== 'stoneware') || grow < .05) return;
    const stone = kind === 'stoneware', a = stone ? .17 : .1, b = stone ? .74 : .6, x0 = x + at(a) - half * .06, x1 = x + at(b) - half * .08, out = w * look.side * (stone ? 1.24 : 1.1) * grow, y0 = top + h * a, y1 = top + h * b, t = h * (stone ? .115 : .09);
    const path = (dx: number, dy: number) => { c.beginPath(); c.moveTo(x0, y0 + dy); c.bezierCurveTo(x0 + out * 1.3 + dx, y0 - h * .04 + dy, x + half + out * 1.12 + dx, y1 - h * .06 + dy, x1, y1 + dy); };
    c.lineCap = 'butt';
    c.strokeStyle = stone ? '#22302f' : '#968f83'; c.lineWidth = t * 1.12; path(0, 0); c.stroke();
    const g = c.createLinearGradient(x + half, 0, x + half + out, 0); (stone ? [[0, '#3b504f'], [.6, '#6c837f'], [1, '#4a6160']] : [[0, '#cbc5ba'], [.6, '#fbf8f2'], [1, '#d8d2c7']]).forEach(([p, q]) => g.addColorStop(p as number, q as string));
    c.strokeStyle = g; c.lineWidth = t * .86; path(0, 0); c.stroke();
    c.strokeStyle = stone ? 'rgba(214,232,226,.4)' : 'rgba(255,255,255,.95)'; c.lineWidth = Math.max(.6, t * .16); path(-t * .06, -t * .2); c.stroke();
  }
  function potHandle(c: Ctx) {
    const p = pot!.handle; if (!p || grow < .05) return;
    const x0 = x + at(p.a) - half * .06, x1 = x + at(p.b) - half * .08, out = w * look.side * 1.22 * grow, y0 = top + h * p.a, y1 = top + h * p.b, t = h * p.thick, g = c.createLinearGradient(0, y0 - t, 0, y1 + t * .4);
    p.tones.forEach(([q, k]) => g.addColorStop(q, k));
    const path = (dx: number, dy: number) => { c.beginPath(); c.moveTo(x0, y0 + dy); c.bezierCurveTo(x0 + out * 1.3 + dx, y0 - h * .05 + dy, x + half + out * 1.14 + dx, y1 - h * .04 + dy, x1, y1 + dy); };
    c.strokeStyle = g; c.lineWidth = t; path(0, 0); c.stroke();
    // round, like the light on the wall: dark along its inner side, lit on top
    ([['rgba(24,14,14,.2)', .5, -.2, .27], ['rgba(24,14,14,.16)', .22, -.32, .4], ['rgba(255,255,255,.3)', .3, .1, -.2], ['rgba(255,255,255,.55)', .1, .12, -.27]] as const).forEach(([k, lw, dx, dy]) => { c.strokeStyle = k; c.lineWidth = t * lw; path(t * dx, t * dy); c.stroke(); });
  }
  function saucer(c: Ctx) {
    if (kind !== 'porcelain' || grow < .05) return;
    const sx = lerp(at(1), w * (.5 + look.side), grow), sy = sx * .15, yy = y - sy * .42;
    c.fillStyle = across(c, x - sx, x + sx, [[0, '#8d877c'], [.3, '#cfc9be'], [.7, '#a59f94'], [1, '#7d776d']]); c.beginPath(); c.ellipse(x, yy + sy * .22, sx * .97, sy, 0, 0, Math.PI * 2); c.fill();
    c.fillStyle = across(c, x - sx, x + sx, [[0, '#c9c3b8'], [.27, '#fffdf9'], [.6, '#ece7de'], [1, '#bdb7ac']]); c.beginPath(); c.ellipse(x, yy, sx, sy, 0, 0, Math.PI * 2); c.fill();
    c.strokeStyle = 'rgba(255,255,255,.9)'; c.lineWidth = Math.max(.6, h * .008); c.stroke();
    const q = c.createRadialGradient(0, 0, .3, 0, 0, 1); q.addColorStop(0, 'rgba(70,58,44,.55)'); q.addColorStop(1, 'rgba(70,58,44,0)');
    c.save(); c.translate(x + sx * .04, yy + sy * .05); c.scale(sx * .7, sy * .72); c.fillStyle = q; c.fillRect(-1, -1, 2, 2); c.restore();
  }

  /** Behind the drink: saucer, handle, the inside of the cup. */
  function back(c: Ctx) {
    c.save(); saucer(c); handle(c);
    const [d, l] = pot?.inside ?? INSIDE[kind];
    // the hollow, seen through the wall while it fills
    band(c, 0, 1); c.fillStyle = across(c, x - half, x + half, [[0, d], [.3, l], [.7, l], [1, d]]); c.globalAlpha = .55; c.fill(); c.globalAlpha = 1;
    const g = c.createLinearGradient(0, top - ry, 0, top + ry); g.addColorStop(0, d); g.addColorStop(1, l); c.fillStyle = g; c.beginPath(); c.ellipse(x, top, rx, ry, 0, 0, Math.PI * 2); c.fill();
    c.restore();
  }

  /** In front of the drink: the wall, [solid] 0 (clear) to 1, and the rim. */
  function front(c: Ctx, solid: number) {
    c.save(); c.globalAlpha = lerp(.16, 1, solid);
    if (pot) { c.save(); band(c, 0, 1); c.clip(); wrap(c, kind as Pot, { x, top, h, half, ry, bend, at, key: f.shape ? '' : `${h}|${w}` }); c.restore(); }
    else { band(c, 0, 1); fill(c, kind); }
    if (kind === 'stoneware') {
      let s = 41; const r = () => (s = (s * 16807) % 2147483647) / 2147483647;
      c.save(); band(c, 0, 1); c.clip();
      for (let i = 0; i < 70; i++) { const u = .06 + r() * .66, a = (r() * 2 - 1) * 1.35, q = h * (.004 + r() * r() * .013); c.fillStyle = r() < .3 ? 'rgba(196,140,96,.55)' : 'rgba(28,30,28,.62)'; c.beginPath(); c.ellipse(x + at(u) * Math.sin(a), top + h * u + ry * Math.cos(a) * .8, q * Math.max(.35, Math.cos(a)), q, 0, 0, Math.PI * 2); c.fill(); }
      c.restore(); band(c, .79, 1); fill(c, 'clay'); c.strokeStyle = 'rgba(24,32,31,.55)'; c.lineWidth = Math.max(.6, h * .012); c.beginPath(); c.ellipse(x, top + h * .79, at(.79), lerp(ry, bend, .79), 0, 0, Math.PI); c.stroke();
    }
    if (kind === 'paper') {
      band(c, .3, .78); fill(c, 'kraft'); c.save(); band(c, .3, .78); c.clip(); c.lineWidth = Math.max(.5, w * .008);
      for (let i = -15; i <= 15; i++) { const a = i / 16 * 1.5, q = Math.sin(a); c.strokeStyle = 'rgba(52,32,16,.34)'; c.beginPath(); c.moveTo(x + at(.3) * q, top + h * .3); c.lineTo(x + at(.8) * q, top + h * .84); c.stroke(); }
      c.restore(); c.strokeStyle = 'rgba(40,24,12,.4)'; c.lineWidth = Math.max(.5, h * .008); [.3, .78].forEach((u) => { c.beginPath(); c.ellipse(x, top + h * u, at(u), lerp(ry, bend, u), 0, 0, Math.PI); c.stroke(); });
    }
    if (kind === 'steel') {
      const g = c.createLinearGradient(0, top, 0, y); g.addColorStop(0, 'rgba(255,255,255,.12)'); g.addColorStop(.55, 'rgba(255,255,255,0)'); g.addColorStop(1, 'rgba(12,16,20,.34)'); band(c, 0, 1); c.fillStyle = g; c.fill();
      c.strokeStyle = 'rgba(30,36,42,.35)'; c.lineWidth = Math.max(.5, h * .008); c.beginPath(); c.ellipse(x, top + h * .87, at(.87), lerp(ry, bend, .87), 0, 0, Math.PI); c.stroke();
    } else { // the counter darkens the foot, the coffee inside warms nothing here
      const g = c.createLinearGradient(0, top + h * .6, 0, y); g.addColorStop(0, 'rgba(30,22,14,0)'); g.addColorStop(1, 'rgba(30,22,14,.26)'); band(c, 0, 1); c.fillStyle = g; c.fill();
    }
    c.globalAlpha = 1;
    if (solid < 1) { band(c, 0, 1); c.strokeStyle = dark ? `rgba(255,255,255,${.5 * (1 - solid)})` : `rgba(50,64,76,${.5 * (1 - solid)})`; c.lineWidth = 1.2; c.stroke(); }
    // the rim is a ring as thick as the wall
    const [l, d] = pot?.rim ?? RIM[kind]; c.fillStyle = across(c, x - rx, x + rx, [[0, d], [.28, l], [.62, l], [1, d]]);
    c.beginPath(); c.ellipse(x, top, rx * 1.012, ry * 1.03, 0, 0, Math.PI * 2); c.ellipse(x, top, rx * (1 - thick), ry * (1 - thick * 1.7), 0, 0, Math.PI * 2, true); c.fill();
    c.strokeStyle = 'rgba(30,26,22,.28)'; c.lineWidth = Math.max(.5, h * .006); c.beginPath(); c.ellipse(x, top, rx * (1 - thick), ry * (1 - thick * 1.7), 0, 0, Math.PI * 2); c.stroke();
    c.restore();
  }

  /** The flutes of the café glass: narrower towards the sides. */
  function flutes(c: Ctx) {
    c.save(); const n = 9; c.lineWidth = Math.max(.7, w * .011);
    for (let i = -n; i <= n; i++) {
      const a = i / (n + .6) * Math.PI / 2, s = Math.sin(a), g = c.createLinearGradient(0, top + h * .24, 0, y);
      g.addColorStop(0, 'rgba(255,255,255,0)'); g.addColorStop(.12, `rgba(255,255,255,${dark ? .34 : .6})`); g.addColorStop(1, `rgba(255,255,255,${dark ? .2 : .42})`);
      const x0 = x + at(.24) * s, x1 = x + at(.97) * s; c.strokeStyle = g; c.beginPath(); c.moveTo(x0, top + h * .24); c.lineTo(x1, y - h * .03); c.stroke();
      const q = c.createLinearGradient(0, top + h * .24, 0, y); q.addColorStop(0, 'rgba(20,12,6,0)'); q.addColorStop(.12, `rgba(20,12,6,${dark ? .3 : .2})`); q.addColorStop(1, 'rgba(20,12,6,.12)');
      c.strokeStyle = q; c.beginPath(); c.moveTo(x0 + w * .014, top + h * .25); c.lineTo(x1 + w * .012, y - h * .03); c.stroke();
    }
    c.restore();
  }
  return { back, front, flutes, ry, inner: (yy: number) => at(Math.min(1, Math.max(0, (yy - top) / (h - bend)))) - half * thick * 1.4 };
}
