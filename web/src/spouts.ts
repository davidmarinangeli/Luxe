// Where the coffee leaves the portafilter in our pictures of the machine, and how it falls into a glass. Mirrors `Spouts` in Look.kt.
import type { GlassSpec } from './glass';
import { inside } from './glassart';

/** One picture: its size, the two spout openings (measured on the picture), the middle of the shelf and the glass's scale there. */
export interface Spouts { w: number; h: number; left: number; right: number; y: number; cx: number; floor: number; scale: number }
export const SPOUTS: Record<'l' | 'p', Spouts> = {
  l: { w: 829, h: 393, left: 829 * .6237, right: 829 * .7195, y: 393 * .403, cx: 829 * .671, floor: 393 * .862, scale: 1.72 },
  p: { w: 393, h: 393 * 16 / 9, left: 393 * .403, right: 393 * .599, y: 393 * 16 / 9 * .516, cx: 393 * .501, floor: 393 * 16 / 9 * .766, scale: 1.95 },
};

/** The streams land this high above the floor (a share of the glass), this far from the wall (its own units). */
const LAND = .08, FREE = 3;

/** A stream from the spout opening at [x]: it falls in one soft curve, leaning in where the glass is narrower than the spouts are apart. */
export function fall(spec: GlassSpec, s: Spouts, x: number) {
  const { half, up } = inside(spec, LAND);
  const off = Math.min(Math.abs(x - s.cx) / s.scale, half - FREE), end = s.floor - up * s.scale;
  return { x, y: s.y, bend: s.y + (end - s.y) * BEND, inX: s.cx + Math.sign(x - s.cx) * off * s.scale, end };
}
/** How far down the stream still hangs straight under the spout. */
const BEND = .15;

export function fallPath(f: ReturnType<typeof fall>) {
  const n = (v: number) => v.toFixed(1);
  return `M${n(f.x)} ${n(f.y)}Q${n(f.x)} ${n(f.bend)} ${n(f.inX)} ${n(f.end)}`;
}
