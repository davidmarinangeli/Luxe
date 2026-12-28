// One cup turning into another around the coffee, which stays where it is: the old wall goes clear, the outline moves, and the new
// material climbs from the foot to the rim behind a line of light. Both walls are the scene's own (coffeescene.ts), cut at that line.
import { mountCoffeeScene } from './coffeescene';
import { cupLook, outline, type Cup } from './cups';
import { vesselOf } from './glassart';
import type { GlassSpec } from './glass';

type Ctx = CanvasRenderingContext2D;
export const TURN_MS = 1150;
const lerp = (a: number, b: number, t: number) => a + (b - a) * t;
export const ss = (a: number, b: number, v: number) => { const t = Math.min(1, Math.max(0, (v - a) / (b - a))); return t * t * (3 - 2 * t); };

/** The light that belongs to each cup, on the counter and behind it. */
export const GLOW: Record<Cup, [number, number, number]> = { glass: [232, 160, 84], cafe: [226, 138, 62], porcelain: [255, 226, 190], stoneware: [96, 168, 156], paper: [214, 150, 92], steel: [150, 184, 212],
  terracotta: [222, 140, 66], ribbed: [240, 214, 158], speckled: [226, 200, 172], fluted: [244, 224, 194], twotone: [186, 142, 128], dipped: [232, 190, 122],
  dusk: [148, 150, 236], bubble: [236, 130, 190], lagoon: [92, 206, 210], drip: [214, 122, 170], mint: [150, 228, 184], celadon: [112, 196, 146] };

/** A layer of the cup kept between frames, so a turn allocates nothing big. */
export function cupPen() {
  const a = document.createElement('canvas'), b = document.createElement('canvas'), none = document.createElement('canvas');
  let kept = '';
  function layer(c: HTMLCanvasElement, w: number, h: number, spec: GlassSpec, size: { h: number; ratio: number; round: number }, unit: number, foot: number, dark: boolean, bare: { solid?: number; grow?: number; bob?: number }, turn?: { to: Cup; k: number }) {
    mountCoffeeScene({ back: c, front: none, w, h, dark, snow: false, bare, geo: { cup: { x: w / 2, y: h - foot, h: unit * size.h }, unit, spoutY: 0, ground: 0 },
      drink: { ratio: size.ratio, round: size.round, hot: false, brown: false, layers: spec.layers, tops: spec.toppings, cup: spec.cup, turn } }).still();
  }
  /** Draws the cup standing at ([x], [y]), [p] (0 to 1) of the way from [from] to [to]. Returns the box it was drawn in. */
  return function paint(c: Ctx, o: { spec: GlassSpec; from: Cup; to: Cup; p: number; x: number; y: number; unit: number; dark: boolean }) {
    const { spec, from, to, p, unit } = o, va = vesselOf({ ...spec, cup: from }), vb = vesselOf({ ...spec, cup: to }), k = ss(.12, .72, p), turning = from !== to && p < 1;
    const size = turning ? { h: lerp(va.h, vb.h, k), ratio: lerp(va.h * va.ratio, vb.h * vb.ratio, k) / lerp(va.h, vb.h, k), round: vb.round } : vb;
    const big = Math.max(va.h * va.ratio * (1 + 2 * va.side), vb.h * vb.ratio * (1 + 2 * vb.side)), foot = unit * .24, w = Math.ceil(unit * (big + .5)), h = Math.ceil(unit * (Math.max(va.h, vb.h) + .55) + foot);
    const hop = turning ? Math.sin(Math.PI * ss(.02, .9, p)) * unit * .07 : 0, x0 = o.x - w / 2, y0 = o.y - h + foot - hop;
    if (!turning) {
      const key = JSON.stringify([to, w, h, unit, o.dark, spec]);
      if (key !== kept) { layer(a, w, h, { ...spec, cup: to }, vb, unit, foot, o.dark, { solid: 1 }); kept = key; }
      c.drawImage(a, x0, y0, w, h);
      return { layer: a, x: x0, y: y0, w, h, foot };
    }
    kept = '';
    // The coffee keeps moving a little after the cup has stopped.
    const bob = Math.sin(p * 21) * .022 * ss(.05, .3, p) * (1 - ss(.6, 1, p)), clear = 1 - ss(0, .26, p), climb = ss(.3, .84, p);
    layer(a, w, h, { ...spec, cup: from }, size, unit, foot, o.dark, { solid: clear, grow: 1 - ss(.02, .34, p), bob }, { to, k: Math.max(.0001, k) });
    layer(b, w, h, { ...spec, cup: to }, size, unit, foot, o.dark, { solid: 1, grow: ss(.46, .96, p), bob }, { to: from, k: Math.max(.0001, 1 - k) });
    const ch = unit * size.h, half = ch * size.ratio / 2, deep = lerp(cupLook(from)?.deep ?? .13, cupLook(to)?.deep ?? .13, k), foot0 = o.y - hop;
    // The line runs along the wall, from under the foot to over the rim; everything over it is still the old cup, everything under it the new one.
    const u = lerp(1.06, -.1, climb), uu = Math.min(1, Math.max(0, u)), belly = lerp(9, 3.6, size.round), hw = half * lerp(outline(from, uu, belly), outline(to, uu, belly), k) * 1.015, ry = half * deep * lerp(1, .62, uu), over = ss(.8, 1, climb) * ry * 3 + ss(.88, 1, climb) * unit * .4, under = (1 - ss(0, .14, climb)) * unit * .32, line = foot0 - ry * uu * .9 - ch * (1 - u) - over + under;
    const edge = (up: boolean) => { c.beginPath(); c.moveTo(x0, line); c.lineTo(o.x - hw, line); c.ellipse(o.x, line, hw, ry, 0, Math.PI, 0, true); c.lineTo(x0 + w, line); c.lineTo(x0 + w, up ? y0 : y0 + h); c.lineTo(x0, up ? y0 : y0 + h); c.closePath(); c.clip(); };
    c.save(); edge(true); c.drawImage(a, x0, y0, w, h); c.restore();
    c.save(); edge(false); c.drawImage(b, x0, y0, w, h); c.restore();
    const on = ss(.02, .12, climb) * (1 - ss(.86, .99, climb));
    if (on > 0) {
      const [r, g, bl] = GLOW[to]; c.save(); c.globalCompositeOperation = o.dark ? 'screen' : 'source-over';
      const gr = c.createRadialGradient(0, 0, 0, 0, 0, 1); gr.addColorStop(0, `rgba(${r},${g},${bl},${.6 * on})`); gr.addColorStop(.55, `rgba(${r},${g},${bl},${.22 * on})`); gr.addColorStop(1, `rgba(${r},${g},${bl},0)`);
      c.save(); c.translate(o.x, line + ry * .5); c.scale(hw * 1.35, unit * .24); c.fillStyle = gr; c.fillRect(-1, -1, 2, 2); c.restore();
      // the ring of light: bright in front, faint behind
      ([[.055, .25], [.022, .7], [.008, 1]] as const).forEach(([lw, al]) => [0, Math.PI].forEach((side) => { c.strokeStyle = `rgba(${Math.round(lerp(r, 255, al))},${Math.round(lerp(g, 252, al))},${Math.round(lerp(bl, 244, al))},${al * on * (side ? .3 : 1)})`; c.lineWidth = Math.max(1, unit * lw); c.beginPath(); c.ellipse(o.x, line, hw, ry, 0, side, side + Math.PI); c.stroke(); }));
      c.restore();
    }
    return { layer: b, x: x0, y: y0, w, h, foot };
  };
}
