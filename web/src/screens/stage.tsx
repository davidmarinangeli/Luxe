// The machine's brew group with the drink standing on its shelf: the picture is the 3D machine, the drink is drawn
// from its layers, so any recipe (custom ones too) stands in the same light.
import { useLayoutEffect, useRef } from 'preact/hooks';
import { DrinkGlass, glassOf } from '../glass';
import type { Drink } from '../machine';
import { fall, fallPath, SPOUTS } from '../spouts';
import { useDock } from '../ui';

export const art = (n: string) => `${import.meta.env.BASE_URL}art/${n}`;
/** Drinks nothing brown runs into: froth, water and the ones made of matcha, cocoa or tea. */
const noCoffee = (d: Drink) => d.kind === 'froth' || d.id === 'hot_water' || /matcha_(cloud|hot|iced)|cocoa|london/.test(d.id) || (!!d.mine && !d.mine.base);

export function Stage({ d, fills, glowAt, stream }: { d: Drink; fills?: number[]; glowAt?: number; stream?: boolean }) {
  const o = useDock() ? 'l' : 'p';
  const spec = glassOf(d), s = SPOUTS[o], box = useRef<HTMLDivElement>(null);
  // The glass grows with the picture, so it stays under the spouts on any screen.
  useLayoutEffect(() => {
    const el = box.current!;
    const fit = () => { if (el.clientWidth) el.style.setProperty('--gs', String(s.scale * el.clientWidth / s.w)); };
    fit();
    const seen = new ResizeObserver(fit);
    seen.observe(el);
    return () => seen.disconnect();
  }, [o]);
  return (
    <div class={`stage ${o} ${!fills && spec.layers.length > 2 ? 'brief' : ''}`}>
      <div class="stage-in" ref={box}>
        <img src={art(`stage_${o}.jpg`)} alt="" />
        {(stream ?? !fills) && !noCoffee(d) ? <svg class="streams" viewBox={`0 0 ${s.w} ${s.h}`} preserveAspectRatio="none" aria-hidden="true">
          {[s.left, s.right].map((x) => fallPath(fall(spec, s, x))).map((p) => <><path d={p} pathLength={1} /><path class="lit" d={p} pathLength={1} /></>)}
        </svg> : null}
        <span class="stage-cup" style={{ '--gw': spec.w, '--gh': spec.h } as any}><DrinkGlass spec={spec} scale={1} fills={fills} glowAt={glowAt} live /></span>
      </div>
    </div>
  );
}

/** The pictures of the guide for how the screen is held now, fetched while the drink is being picked, so the guide
 *  never waits and works without a network (the service worker keeps them). */
export function prefetchArt() {
  const o = innerWidth > innerHeight ? 'l' : 'p';
  const names = ['stage', 'basket', 'jug', 'froth', 'select', 'grind', 'start', 'tamp', 'lock'].map((n) => `${n}_${o}.jpg`).concat(['grind', 'start', 'tamp', 'lock'].map((n) => `${n}_${o}.mp4`));
  setTimeout(() => names.forEach((n) => { void fetch(art(n)).catch(() => {}); }), 2500);
}
