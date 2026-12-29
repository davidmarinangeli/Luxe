// A drink's glass in the lists: the very one that stands under the spouts (coffeescene.ts), full and still. The same
// GlassSpec feeds both for the machine's drinks, every recipe and the owner's custom drinks.
import { useEffect, useLayoutEffect, useRef, useState } from 'preact/hooks';
import { mountCoffeeScene } from './coffeescene';
import type { GlassSpec } from './glass';
import { useDark } from './theme';
import { cupLook } from './cups';
import { onSkin, potLook, skinned } from './pots';

/** One family of double-walled glasses: a low bowl for espresso, a wide one for cappuccino, tall ones for the rest. Height is in units of the espresso glass. */
export function vesselOf(s: GlassSpec): { h: number; ratio: number; round: number; side: number } {
  const v = plainVessel(s), look = cupLook(s.cup), k = s.size ?? 1;
  if (!look) return { ...v, h: v.h * k, side: 0 };
  const [h, ratio] = look.size[s.vessel];
  return { h: v.h * h * k, ratio, round: v.round, side: look.side };
}
function plainVessel(s: GlassSpec): { h: number; ratio: number; round: number } {
  if (s.vessel === 'cup') return { h: Math.max(.94, s.h / 44), ratio: 1.16, round: 1 };
  if (s.vessel === 'mug') return { h: 1.3, ratio: .84, round: .55 };
  if (s.vessel === 'tall') return { h: 1.62, ratio: .64, round: .3 };
  return s.h < 55 ? { h: 1.12, ratio: .92, round: .25 } : { h: 1.52, ratio: .72, round: .2 };
}

/** Height of the espresso glass at scale 1, and the room around a glass for its shadow and what stands on top. */
const UNIT = 46, SIDE = 6, FOOT = 7;

/** Changes when the picture of a pottery cup's glaze has come, for a cup [half] a rim wide: time to paint it again. */
export function useSkin(cup: string | undefined, half: number) {
  const dots = half * Math.min(3, devicePixelRatio || 1), [got, set] = useState(0);
  useEffect(() => { if (!cup || !potLook(cup)) return; const look = () => set((v) => Math.max(v, skinned(cup, dots))); look(); return onSkin(look); }, [cup, dots]);
  return got;
}

/** [max]: the widest it may get, handle and saucer included; a wider cup is drawn smaller. */
export function DrinkGlass({ spec, scale: want = 1, lit, max }: { spec: GlassSpec; scale?: number; lit?: number; max?: number }) {
  const ref = useRef<HTMLCanvasElement>(null), dark = useDark();
  const v = vesselOf(spec), full = UNIT * v.h * v.ratio * (1 + v.side * 2), scale = max ? Math.min(want, max / full) : want, h = UNIT * v.h * scale, gw = h * v.ratio, up = spec.toppings?.includes('cream') ? gw * .42 : gw * (cupLook(spec.cup)?.deep ?? .13) * .62;
  const w = Math.round(gw * (1 + v.side * 2) + SIDE * 2), tall = Math.round(h + up + FOOT);
  const key = JSON.stringify([spec, w, tall, lit]), skin = useSkin(spec.cup, gw / 2);
  useLayoutEffect(() => {
    const c = ref.current!;
    mountCoffeeScene({ back: c, front: document.createElement('canvas'), w, h: tall, dark, snow: false, bare: { lit },
      drink: { ratio: v.ratio, round: v.round, hot: false, brown: false, layers: spec.layers, tops: spec.toppings, cup: spec.cup },
      geo: { cup: { x: w / 2, y: tall - FOOT, h }, spoutY: 0, ground: 0 } }).still();
  }, [key, dark, skin]);
  return <canvas class="cup-art" ref={ref} style={{ width: `${w}px`, height: `${tall}px` }} aria-hidden="true" />;
}
