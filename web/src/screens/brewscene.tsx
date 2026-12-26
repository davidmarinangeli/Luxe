// The drink under the spouts, painted like "Buy me a coffee": one scene for the first screen and the shot, any drink, light or dark.
import { useLayoutEffect, useRef } from 'preact/hooks';
import { mountCoffeeScene, type Scene, type SceneDrink } from '../coffeescene';
import { glassOf, type GlassSpec } from '../glass';
import type { Drink } from '../machine';

/** Drinks nothing brown runs into: froth, water and the ones made of matcha, cocoa or tea. */
export const noCoffee = (d: Drink) => d.kind === 'froth' || d.id === 'hot_water' || /matcha_(cloud|hot|iced)|cocoa|london/.test(d.id) || (!!d.mine && !d.mine.base);

/** One family of double-walled glasses: a low bowl for espresso, a wide one for cappuccino, tall ones for the rest. Height is in units of the espresso glass. */
export function vesselOf(s: GlassSpec): { h: number; ratio: number; round: number } {
  if (s.vessel === 'cup') return { h: Math.max(.94, s.h / 44), ratio: 1.16, round: 1 };
  if (s.vessel === 'mug') return { h: 1.3, ratio: .84, round: .55 };
  if (s.vessel === 'tall') return { h: 1.62, ratio: .64, round: .3 };
  return s.h < 55 ? { h: 1.12, ratio: .92, round: .25 } : { h: 1.52, ratio: .72, round: .2 };
}

export interface Spot { x: number; y: number; unit: number }

export function BrewScene({ d, dark, spot, live }: { d: Drink; dark: boolean; spot: (w: number, h: number) => Spot; live?: { fills: number[]; flow: boolean } }) {
  const box = useRef<HTMLDivElement>(null), back = useRef<HTMLCanvasElement>(null), front = useRef<HTMLCanvasElement>(null);
  const now = useRef(live); now.current = live;
  useLayoutEffect(() => {
    const el = box.current!, calm = matchMedia('(prefers-reduced-motion: reduce)');
    let scene: Scene | null = null, w = 0, h = 0;
    const build = () => {
      scene?.stop(); w = el.clientWidth; h = el.clientHeight; if (!w || !h) return;
      const spec = glassOf(d), v = vesselOf(spec), at = spot(w, h), gh = at.unit * v.h;
      const drink: SceneDrink = { ratio: v.ratio, round: v.round, hot: spec.hot, brown: !noCoffee(d), layers: spec.layers };
      scene = mountCoffeeScene({ back: back.current!, front: front.current!, w, h, dark, snow: false, drink, live: now.current ? () => now.current! : undefined,
        geo: { cup: { x: at.x, y: at.y, h: gh }, unit: at.unit, spoutY: at.y - Math.max(at.unit * 1.42, gh + at.unit * .3), ground: at.y - at.unit * .22 } });
      if (calm.matches) scene.still(); else scene.start();
    };
    build();
    const seen = new ResizeObserver(() => { if (el.clientWidth !== w || el.clientHeight !== h) build(); });
    seen.observe(el);
    return () => { seen.disconnect(); scene?.stop(); };
  }, [d.id, dark]);
  return <div class="brewscene" ref={box} aria-hidden="true"><canvas ref={back} /><canvas ref={front} /></div>;
}

/** Where the glass stands. A phone held upright keeps the words below it, the dock keeps them at its left. */
export const homeSpot = (dock: boolean) => (w: number, h: number): Spot => dock
  ? { x: w * .69, y: h * .60, unit: h * .21 }
  : { x: w * .5, y: Math.min(276, h * .37), unit: Math.min(88, w * .23) };
/** Under the question of how it tasted: the picture has the whole page on a phone. */
export const tasteSpot = (dock: boolean) => dock ? shotSpot(true) : (w: number, h: number): Spot => ({ x: w * .5, y: h * .56, unit: Math.min(h * .19, w * .36) });
export const shotSpot = (dock: boolean) => (w: number, h: number): Spot => dock
  ? { x: w * .72, y: h * .84, unit: h * .29 }
  : { x: w * .5, y: h * .82, unit: Math.min(h * .27, w * .36) };
