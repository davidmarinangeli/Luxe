// One cup drawn by itself: standing, or turning round itself on its way from the shelf to the counter, with a ring of its own light going up it.
import { mountCoffeeScene } from './coffeescene';
import { cupLook, outline, type Cup } from './cups';
import { vesselOf } from './glassart';
import { skinned } from './pots';
import type { GlassSpec } from './glass';

type Ctx = CanvasRenderingContext2D;
export const lerp = (a: number, b: number, t: number) => a + (b - a) * t;
export const ss = (a: number, b: number, v: number) => { const t = Math.min(1, Math.max(0, (v - a) / (b - a))); return t * t * (3 - 2 * t); };

/** The light that belongs to each cup, on the counter and behind it. */
export const GLOW: Record<Cup, [number, number, number]> = { glass: [232, 160, 84], cafe: [226, 138, 62], porcelain: [255, 226, 190], stoneware: [96, 168, 156], paper: [214, 150, 92], steel: [150, 184, 212],
  terracotta: [222, 140, 66], ribbed: [240, 214, 158], speckled: [226, 200, 172], fluted: [244, 224, 194], twotone: [186, 142, 128], dipped: [232, 190, 122],
  dusk: [148, 150, 236], bubble: [236, 130, 190], lagoon: [92, 206, 210], drip: [214, 122, 170], mint: [150, 228, 184], celadon: [112, 196, 146] };

export interface Pose { x: number; y: number; unit: number; /** Turned, in radians. */ spin?: number; /** The coffee's surface, up or down. */ bob?: number; /** The ring of light, 0 at the foot to 1 over the rim. */ ring?: number }
/** A layer kept between frames: a cup that stands still is painted once. */
export function cupPen() {
  const a = document.createElement('canvas'), none = document.createElement('canvas');
  let kept = '';
  return function paint(c: Ctx, spec: GlassSpec, cup: Cup, dark: boolean, { x, y, unit, spin = 0, bob = 0, ring = 0 }: Pose) {
    const v = vesselOf({ ...spec, cup }), foot = unit * .24, w = Math.ceil(unit * (v.h * v.ratio * (1 + 2 * v.side) + .5)), h = Math.ceil(unit * (v.h + .55) + foot), x0 = x - w / 2, y0 = y - h + foot;
    const key = JSON.stringify([cup, w, h, dark, spec, spin, bob, spin ? 0 : skinned(cup, unit * v.h * v.ratio / 2 * (devicePixelRatio || 1))]);
    if (key !== kept) {
      kept = key; mountCoffeeScene({ back: a, front: none, w, h, dark, snow: false, bare: { solid: 1, spin, bob }, geo: { cup: { x: w / 2, y: h - foot, h: unit * v.h }, unit, spoutY: 0, ground: 0 },
        drink: { ratio: v.ratio, round: v.round, hot: false, brown: false, layers: spec.layers, tops: spec.toppings, cup } }).still();
    }
    c.drawImage(a, x0, y0, w, h);
    const on = ss(0, .1, ring) * (1 - ss(.86, 1, ring));
    if (on > 0) {
      const ch = unit * v.h, half = ch * v.ratio / 2, u = lerp(1.03, -.06, ring), uu = Math.min(1, Math.max(0, u)), hw = half * outline(cup, uu, lerp(9, 3.6, v.round)) * 1.015, ry = half * (cupLook(cup)?.deep ?? .13) * lerp(1, .62, uu), line = y - ry * uu * .9 - ch * (1 - u), [r, g, b] = GLOW[cup];
      c.save(); c.globalCompositeOperation = dark ? 'screen' : 'source-over';
      const gr = c.createRadialGradient(0, 0, 0, 0, 0, 1); gr.addColorStop(0, `rgba(${r},${g},${b},${.6 * on})`); gr.addColorStop(.55, `rgba(${r},${g},${b},${.2 * on})`); gr.addColorStop(1, `rgba(${r},${g},${b},0)`);
      c.save(); c.translate(x, line + ry * .5); c.scale(hw * 1.35, unit * .24); c.fillStyle = gr; c.fillRect(-1, -1, 2, 2); c.restore();
      ([[.055, .25], [.022, .7], [.008, 1]] as const).forEach(([lw, al]) => [0, Math.PI].forEach((far) => { c.strokeStyle = `rgba(${Math.round(lerp(r, 255, al))},${Math.round(lerp(g, 252, al))},${Math.round(lerp(b, 244, al))},${al * on * (far ? .3 : 1)})`; c.lineWidth = Math.max(1, unit * lw); c.beginPath(); c.ellipse(x, line, hw, ry, 0, far, far + Math.PI); c.stroke(); }));
      c.restore();
    }
    return { key, layer: a, x: x0, y: y0, w, h, foot };
  };
}
