// The drink under the spouts, painted like "Buy me a coffee": one scene for the first screen and the shot, any drink, light or dark.
import { useLayoutEffect, useRef } from 'preact/hooks';
import { mountCoffeeScene, type Scene, type SceneDrink } from '../coffeescene';
import { glassOf, type GlassSpec } from '../glass';
import { useSkin, vesselOf } from '../glassart';
import type { Drink } from '../machine';
import { cupOf } from '../cupchoice';

/** Drinks nothing brown runs into: froth, water and the ones made of matcha, cocoa or tea. */
export const noCoffee = (d: Drink) => d.kind === 'froth' || d.id === 'hot_water' || /matcha_(cloud|hot|iced)|cocoa|london/.test(d.id) || (!!d.mine && !d.mine.base);

export interface Spot { x: number; y: number; unit: number }
export const sceneGeo = (at: Spot, gh: number) => ({ cup: { x: at.x, y: at.y, h: gh }, unit: at.unit, spoutY: at.y - Math.max(at.unit * 1.42, gh + at.unit * .3), ground: at.y - at.unit * .22 });

export function BrewScene({ d, dark, spot, live, hand, full }: { full?: boolean; d: Drink; dark: boolean; hand?: 'glass' | 'jug'; spot: (w: number, h: number) => Spot; live?: { fills: number[]; flow: boolean } }) {
  const box = useRef<HTMLDivElement>(null), back = useRef<HTMLCanvasElement>(null), front = useRef<HTMLCanvasElement>(null);
  const now = useRef(live); now.current = live; const skin = useSkin(cupOf(d.id), 100);
  useLayoutEffect(() => {
    const el = box.current!, calm = matchMedia('(prefers-reduced-motion: reduce)');
    let scene: Scene | null = null, w = 0, h = 0;
    const build = () => {
      scene?.stop(); w = el.clientWidth; h = el.clientHeight; if (!w || !h) return;
      const spec = glassOf(d), v = vesselOf(spec), at = spot(w, h), gh = at.unit * v.h;
      const drink: SceneDrink = { ratio: v.ratio, round: v.round, hot: spec.hot, brown: !noCoffee(d), layers: spec.layers, tops: spec.toppings, cup: spec.cup };
      scene = mountCoffeeScene({ back: back.current!, front: front.current!, w, h, dark, snow: false, drink, hand, full, live: now.current ? () => now.current! : undefined,
        geo: sceneGeo(at, gh) });
      if (calm.matches) scene.still(); else scene.start();
    };
    build();
    const seen = new ResizeObserver(() => { if (el.clientWidth !== w || el.clientHeight !== h) build(); });
    seen.observe(el);
    return () => { seen.disconnect(); scene?.stop(); };
  }, [d.id, dark, hand, cupOf(d.id), skin]);
  return <div class="brewscene" ref={box} aria-hidden="true"><canvas ref={back} /><canvas ref={front} /></div>;
}

/** Where the glass stands. A phone held upright keeps the words below it, the dock keeps them at its left. */
export const homeSpot = (dock: boolean, long = false) => (w: number, h: number): Spot => {
  if (dock) return { x: (w + Math.min(w * .5, 390)) / 2, y: h * .655, unit: h * .275 };
  const y = homeWords(h, long) - (long ? 194 : 158);
  return { x: w * .5, y, unit: Math.min(100, w * .265, (y - 50) * .42) };
};
/** How far down the words of the first screen reach on an upright phone: the row of cups below them stays above the menu. */
export const homeWords = (h: number, long: boolean) => Math.min(long ? 476 : 440, Math.max(long ? 356 : 320, h - 236));
/** Under the question of how it tasted: the picture has the whole page on a phone. */
export const tasteSpot = (dock: boolean) => dock ? shotSpot(true) : (w: number, h: number): Spot => ({ x: w * .5, y: h * .56, unit: Math.min(h * .19, w * .36) });
export const shotSpot = (dock: boolean) => (w: number, h: number): Spot => dock
  ? { x: w * .72, y: h * .84, unit: h * .29 }
  : { x: w * .5, y: h * .82, unit: Math.min(h * .27, w * .36) };
/** Once the shot is over the dock has the yield card at the right: the cup stands between it and the words. */
export const doneSpot = (w: number, h: number): Spot => ({ x: w * .535, y: h * .84, unit: h * .27 });
