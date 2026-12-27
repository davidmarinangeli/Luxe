// A drink's glass in the lists: the very one that stands under the spouts (coffeescene.ts), full and still. The same
// GlassSpec feeds both for the machine's drinks, every recipe and the owner's custom drinks.
import { useLayoutEffect, useRef } from 'preact/hooks';
import { mountCoffeeScene } from './coffeescene';
import type { GlassSpec } from './glass';
import { useDark } from './theme';

/** One family of double-walled glasses: a low bowl for espresso, a wide one for cappuccino, tall ones for the rest. Height is in units of the espresso glass. */
export function vesselOf(s: GlassSpec): { h: number; ratio: number; round: number } {
  if (s.vessel === 'cup') return { h: Math.max(.94, s.h / 44), ratio: 1.16, round: 1 };
  if (s.vessel === 'mug') return { h: 1.3, ratio: .84, round: .55 };
  if (s.vessel === 'tall') return { h: 1.62, ratio: .64, round: .3 };
  return s.h < 55 ? { h: 1.12, ratio: .92, round: .25 } : { h: 1.52, ratio: .72, round: .2 };
}

/** Height of the espresso glass at scale 1, and the room around a glass for its shadow and what stands on top. */
const UNIT = 46, SIDE = 6, FOOT = 7;

export function DrinkGlass({ spec, scale = 1, lit }: { spec: GlassSpec; scale?: number; lit?: number }) {
  const ref = useRef<HTMLCanvasElement>(null), dark = useDark();
  const v = vesselOf(spec), h = UNIT * v.h * scale, gw = h * v.ratio, up = spec.toppings?.includes('cream') ? gw * .42 : gw * .08;
  const w = Math.round(gw + SIDE * 2), tall = Math.round(h + up + FOOT);
  const key = JSON.stringify([spec, w, tall, lit]);
  useLayoutEffect(() => {
    const c = ref.current!;
    mountCoffeeScene({ back: c, front: document.createElement('canvas'), w, h: tall, dark, snow: false, bare: { lit },
      drink: { ratio: v.ratio, round: v.round, hot: false, brown: false, layers: spec.layers, tops: spec.toppings },
      geo: { cup: { x: w / 2, y: tall - FOOT, h }, spoutY: 0, ground: 0 } }).still();
  }, [key, dark]);
  return <canvas class="cup-art" ref={ref} style={{ width: `${w}px`, height: `${tall}px` }} aria-hidden="true" />;
}
