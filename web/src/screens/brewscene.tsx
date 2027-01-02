// The drink under the spouts, painted like "Buy me a coffee": one scene for the first screen and the shot, any drink, light or dark.
import { useLayoutEffect, useRef } from 'preact/hooks';
import { mountCoffeeScene, type Scene, type SceneDrink } from '../coffeescene';
import { glassOf, type GlassSpec } from '../glass';
import { useSkin, vesselOf } from '../glassart';
import type { Drink } from '../machine';
import { cupOf } from '../cupchoice';
import { cupPen, ss } from '../cupturn';

/** Drinks nothing brown runs into: froth, water and the ones made of matcha, cocoa or tea. */
export const noCoffee = (d: Drink) => d.kind === 'froth' || d.id === 'hot_water' || /matcha_(cloud|hot|iced)|cocoa|london/.test(d.id) || (!!d.mine && !d.mine.base);

export interface Spot { x: number; y: number; unit: number }
export const sceneGeo = (at: Spot, gh: number) => ({ cup: { x: at.x, y: at.y, h: gh }, unit: at.unit, spoutY: at.y - Math.max(at.unit * 1.42, gh + at.unit * .3), ground: at.y - at.unit * .22 });

const HOP = 1500;
/** The cup makes itself noticed, once: it hops, looks round to one side and back, and a ring of its own light goes up it. */
function Hop({ d, dark, spot, away, poured }: { d: Drink; dark: boolean; spot: (w: number, h: number) => Spot; away: { current: boolean }; poured: { current: boolean } }) {
  const ref = useRef<HTMLCanvasElement>(null);
  useLayoutEffect(() => {
    if (matchMedia('(prefers-reduced-motion: reduce)').matches) return;
    const c = ref.current!, w = c.clientWidth, h = c.clientHeight, x = c.getContext('2d')!, r = Math.min(2, devicePixelRatio || 1), pen = cupPen(), at = spot(w, h), spec = glassOf(d), cup = cupOf(d.id);
    c.width = w * r; c.height = h * r; x.scale(r, r);
    let raf = 0, t0 = 0;
    const frame = (now: number) => {
      if (!t0 && !poured.current) { raf = requestAnimationFrame(frame); return; }
      t0 ||= now; const p = (now - t0) / HOP; x.clearRect(0, 0, w, h);
      if (p >= 1) { away.current = false; return; }
      raf = requestAnimationFrame(frame); away.current = true;
      const up = Math.sin(Math.PI * Math.min(1, p / .42)), again = p > .42 && p < .62 ? Math.sin(Math.PI * (p - .42) / .2) : 0;
      pen(x, spec, cup, dark, { ...at, y: at.y - at.unit * (.13 * up + .025 * again), spin: Math.sin(Math.PI * 2 * ss(0, .8, p)) * .5 * (1 - p * .5), bob: Math.sin(p * 24) * .03 * (1 - p) * ss(.05, .3, p), ring: ss(.3, 1, p) });
    };
    raf = requestAnimationFrame(frame);
    return () => { cancelAnimationFrame(raf); away.current = false; };
  }, []);
  return <canvas ref={ref} />;
}

export function BrewScene({ d, dark, spot, live, hand, full, nudge }: { full?: boolean; /** The cup asks to be tapped. */ nudge?: boolean; d: Drink; dark: boolean; hand?: 'glass' | 'jug'; spot: (w: number, h: number) => Spot; live?: { fills: number[]; flow: boolean } }) {
  const box = useRef<HTMLDivElement>(null), back = useRef<HTMLCanvasElement>(null), front = useRef<HTMLCanvasElement>(null);
  const away = useRef(false), poured = useRef(false), now = useRef(live); now.current = live; const spotNow = useRef(spot), moved = useRef(() => {}); spotNow.current = spot; const skin = useSkin(cupOf(d.id), 100);
  useLayoutEffect(() => {
    const el = box.current!, calm = matchMedia('(prefers-reduced-motion: reduce)');
    let scene: Scene | null = null, w = 0, h = 0, stood = '';
    const place = () => JSON.stringify(spotNow.current(el.clientWidth, el.clientHeight));
    const build = () => {
      scene?.stop(); w = el.clientWidth; h = el.clientHeight; if (!w || !h) return;
      stood = place();
      const spec = glassOf(d), v = vesselOf(spec), at = spotNow.current(w, h), gh = at.unit * v.h;
      const drink: SceneDrink = { ratio: v.ratio, round: v.round, hot: spec.hot, brown: !noCoffee(d), layers: spec.layers, tops: spec.toppings, cup: spec.cup };
      scene = mountCoffeeScene({ back: back.current!, front: front.current!, w, h, dark, snow: false, drink, hand, full, away: (all) => { poured.current = all; return away.current; }, live: now.current ? () => now.current! : undefined,
        geo: sceneGeo(at, gh) });
      if (calm.matches) scene.still(); else scene.start();
    };
    build();
    const seen = new ResizeObserver(() => { if (el.clientWidth !== w || el.clientHeight !== h) build(); });
    seen.observe(el);
    moved.current = () => { if (stood && place() !== stood) build(); };
    return () => { seen.disconnect(); scene?.stop(); };
  }, [d.id, dark, hand, cupOf(d.id), skin]);
  // Turned, the page can give the cup another place without the picture changing its size again.
  useLayoutEffect(() => moved.current());
  return <div class="brewscene" ref={box} aria-hidden="true"><canvas ref={back} /><canvas ref={front} />{nudge ? <Hop d={d} dark={dark} spot={spot} away={away} poured={poured} /> : null}</div>;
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
