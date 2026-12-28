// The cups, one at a time: the machine draws back, the cup you tapped comes forward, and every tap turns it into the next one around the
// coffee that is in it. Using one puts it back under the spouts, still full.
import { useLayoutEffect, useRef, useState } from 'preact/hooks';
import { t } from '../i18n';
import type { Drink } from '../machine';
import { DrinkGlass, glassOf } from '../glass';
import { vesselOf } from '../glassart';
import { CUPS, type Cup } from '../cups';
import { potLook, skinOf, type Pot } from '../pots';
import { GLOW, TURN_MS, cupPen, ss } from '../cupturn';
import { cupOf, flight, sawCups, setCup, setCupForAll } from '../cupchoice';
import { mountCoffeeScene } from '../coffeescene';
import { chime } from '../sound';
import { useDark } from '../theme';
import { useDock } from '../ui';
import { sceneGeo } from './brewscene';

const FLY = 820, lerp = (a: number, b: number, k: number) => a + (b - a) * k;

export function CupPicker({ d }: { d: Drink }) {
  const dark = useDark(), dock = useDock(), was = useRef(cupOf(d.id)).current;
  const [cup, show] = useState<Cup>(was);
  const [moving, setMoving] = useState(!!flight.from);
  const canvas = useRef<HTMLCanvasElement>(null), hit = useRef<HTMLButtonElement>(null);
  /** What the loop reads: the turn under way, the ones still to come and the way home. */
  const st = useRef({ from: was, to: was, at: 0, next: null as Cup | null, home: 0, done: () => {} }).current;
  const spec = glassOf(d), row = useRef<HTMLDivElement>(null);
  // The row keeps the cup in its middle, and the next one's skin is made while nothing moves.
  const first = useRef(true);
  useLayoutEffect(() => {
    const r = row.current!, b = r.children[CUPS.indexOf(cup)] as HTMLElement;
    r.scrollTo({ left: b.offsetLeft - (r.clientWidth - b.offsetWidth) / 2, behavior: first.current ? 'instant' : 'smooth' }); first.current = false;
    const next = CUPS[(CUPS.indexOf(cup) + 1) % CUPS.length], wait = setTimeout(() => { if (potLook(next)) skinOf(next as Pot, 2); }, TURN_MS + 150);
    return () => clearTimeout(wait);
  }, [cup]);

  const turn = (c: Cup) => { if (c === cup || st.home) return; show(c); st.next = c; chime('dial'); };
  const leave = (save: () => void) => { if (st.home) return; save(); st.done = () => { flight.back = !!flight.from; history.back(); }; if (flight.from) { setMoving(true); st.home = performance.now(); } else st.done(); };

  useLayoutEffect(sawCups, []); // no need to show them off on the first screen any more
  useLayoutEffect(() => {
    const c = canvas.current!, box = c.getBoundingClientRect(), w = c.clientWidth, h = c.clientHeight, r = Math.min(2, devicePixelRatio || 1), x = c.getContext('2d')!, pen = cupPen();
    c.width = Math.round(w * r); c.height = Math.round(h * r); x.setTransform(r, 0, 0, r, 0, 0);
    const calm = matchMedia('(prefers-reduced-motion: reduce)').matches;
    // One size for all six: the tallest and the widest fit.
    const all = CUPS.map((k) => vesselOf({ ...spec, cup: k })), high = Math.max(...all.map((v) => v.h)), wide = Math.max(...all.map((v) => v.h * v.ratio * (1 + 2 * v.side)));
    // Upright it stands over the words, lying down beside them.
    const words = c.parentElement!.querySelector<HTMLElement>('.cup-words')!, right = words.offsetLeft + words.offsetWidth + 14, top = words.offsetTop, up = Math.min(h * .36 / high, (top - 100) / (high + .14), w * .8 / wide);
    const here = dock ? { x: (right + w) / 2, y: h * .8, unit: Math.min(h * .62 / high, (w - right - 30) / wide) } : { x: w * .5, y: top - 20 - up * .14, unit: up };
    const b = hit.current!.style; b.left = `${here.x - here.unit * wide / 2}px`; b.top = `${here.y - here.unit * high}px`; b.width = `${here.unit * wide}px`; b.height = `${here.unit * high + 16}px`;
    const from = flight.from && { x: flight.from.x - box.left, y: flight.from.y - box.top, unit: flight.from.unit };
    // The machine as it stood on the screen before, ready to draw back.
    let rig: HTMLCanvasElement | null = null, rigH = 0;
    if (from) { rig = document.createElement('canvas'); const v = vesselOf(spec), geo = sceneGeo(from, from.unit * v.h); rigH = geo.spoutY + from.unit * .1; mountCoffeeScene({ back: rig, front: document.createElement('canvas'), w, h, dark, snow: false, rig: true, geo }).still(); }
    const puff = document.createElement('canvas'); puff.width = puff.height = 64; { const p = puff.getContext('2d')!, g = p.createRadialGradient(32, 32, 0, 32, 32, 32); g.addColorStop(0, dark ? 'rgba(222,228,234,1)' : 'rgba(255,255,255,1)'); g.addColorStop(1, 'rgba(255,255,255,0)'); p.fillStyle = g; p.fillRect(0, 0, 64, 64); }
    const mirror = document.createElement('canvas'), m = mirror.getContext('2d')!;
    let raf = 0, t0 = 0, last: ReturnType<typeof pen> | null = null, tone = [...GLOW[st.to]];
    const frame = (now: number) => {
      raf = requestAnimationFrame(frame); t0 ||= now;
      const inn = calm || !from ? 1 : ss(0, 1, (now - t0) / FLY), out = st.home ? ss(0, 1, (now - st.home) / FLY) : 0, e = from ? inn * (1 - out) : 1;
      if (st.home && (out >= 1 || calm)) { cancelAnimationFrame(raf); st.done(); return; }
      let p = calm ? 1 : Math.min(1, (now - st.at) / TURN_MS);
      if (st.next && p >= .8) { st.from = st.to; st.to = st.next; st.next = null; st.at = now; p = calm ? 1 : 0; }
      const s = from ? { x: lerp(from.x, here.x, e), y: lerp(from.y, here.y, e), unit: lerp(from.unit, here.unit, e) } : here;
      GLOW[st.to].forEach((v, i) => { tone[i] += (v - tone[i]) * .07; });
      const [cr, cg, cb] = tone.map(Math.round), ground = s.y - s.unit * .22;
      // the room: a spot on the cup in its own light, and the counter it stands on
      let g = x.createRadialGradient(w * .72, -h * .1, 0, w * .72, -h * .1, Math.max(w, h));
      (dark ? [[0, '#30353a'], [.46, '#171a1d'], [1, '#0c0e10']] : [[0, '#ffffff'], [.48, '#eceef0'], [1, '#d6dbdf']]).forEach(([a, q]) => g.addColorStop(a as number, q as string)); x.fillStyle = g; x.fillRect(0, 0, w, h);
      if (dark) { x.fillStyle = `rgba(8,10,12,${.55 * e})`; x.fillRect(0, 0, w, h); }
      const big = s.unit * lerp(1.7, 2.5, e); g = x.createRadialGradient(s.x, s.y - s.unit * .5, 0, s.x, s.y - s.unit * .5, big); g.addColorStop(0, `rgba(${cr},${cg},${cb},${dark ? .34 : .5})`); g.addColorStop(.5, `rgba(${cr},${cg},${cb},${dark ? .1 : .16})`); g.addColorStop(1, `rgba(${cr},${cg},${cb},0)`); x.fillStyle = g; x.fillRect(0, 0, w, h);
      g = x.createLinearGradient(0, ground, 0, h); (dark ? [[0, 'rgba(255,255,255,.1)'], [.12, 'rgba(255,255,255,.045)'], [1, 'rgba(0,0,0,.35)']] : [[0, 'rgba(255,255,255,.95)'], [.12, 'rgba(238,241,243,.9)'], [1, 'rgba(202,209,215,.9)']]).forEach(([a, q]) => g.addColorStop(a as number, q as string)); x.fillStyle = g; x.fillRect(0, ground, w, h - ground);
      x.fillStyle = dark ? 'rgba(255,255,255,.22)' : 'rgba(60,76,90,.2)'; x.fillRect(0, ground, w, 1);
      // its light on the counter
      x.save(); x.translate(s.x, s.y + s.unit * .06); x.scale(s.unit * 1.5, s.unit * .2); g = x.createRadialGradient(0, 0, 0, 0, 0, 1); g.addColorStop(0, `rgba(${cr},${cg},${cb},${.4 * e})`); g.addColorStop(1, `rgba(${cr},${cg},${cb},0)`); x.fillStyle = g; x.fillRect(-1, -1, 2, 2); x.restore();
      if (rig && e < 1) x.drawImage(rig, 0, -rigH * ss(0, .8, e) * 1.05, w, h);
      // the polished counter gives it back, faintly
      if (last && e > .3) { const f = last.h - last.foot, tall = Math.ceil(s.unit * .5); mirror.width = last.w; mirror.height = tall; m.save(); m.scale(1, -1); m.drawImage(last.layer, 0, -f, last.w, last.h); m.restore(); m.globalCompositeOperation = 'destination-in'; const q = m.createLinearGradient(0, 0, 0, tall); q.addColorStop(0, '#000'); q.addColorStop(1, 'rgba(0,0,0,0)'); m.fillStyle = q; m.fillRect(0, 0, last.w, tall); x.globalAlpha = (dark ? .3 : .22) * ss(.3, 1, e); x.drawImage(mirror, last.x, last.y + f + s.unit * .1); x.globalAlpha = 1; }
      last = pen(x, { spec, from: st.from, to: st.to, p, ...s, dark });
      if (spec.hot && !calm) { const v = vesselOf({ ...spec, cup: st.to }), top = s.y - s.unit * v.h; x.save(); if (dark) x.globalCompositeOperation = 'screen'; for (let i = 0; i < 9; i++) { const k = (now / 6400 + i / 9) % 1, q = s.unit * (.2 + k * .5); x.globalAlpha = Math.sin(Math.pow(k, .6) * Math.PI) * (dark ? .1 : .42); x.drawImage(puff, s.x + Math.sin(i * 2.6) * s.unit * v.h * v.ratio * .26 + Math.sin(k * 5 + i) * s.unit * .08 * k - q / 2, top - k * s.unit * .95 - q, q, q * 2); } x.restore(); }
      if (inn >= 1 && !st.home && moving) setMoving(false);
    };
    raf = requestAnimationFrame(frame);
    return () => cancelAnimationFrame(raf);
  }, [dark, dock]);

  const max = 50;
  return (
    <main class={`cup-stage ${moving ? 'moving' : ''}`}>
      <canvas ref={canvas} aria-hidden="true" />
      <button class="cup-hit" ref={hit} aria-label={t('cup_tap')} onClick={() => turn(CUPS[(CUPS.indexOf(cup) + 1) % CUPS.length])} />
      <section class="cup-words">
        <h1 class="h swap" key={cup} aria-live="polite">{t(`cup_${cup}`)}</h1>
        <p>{t('cup_tap')}</p>
        <div class="cup-row" ref={row} role="group" aria-label={t('cup_title')}>
          {CUPS.map((k) => <button key={k} class={k === cup ? 'on' : ''} aria-pressed={k === cup} aria-label={t(`cup_${k}`)} onClick={() => turn(k)}><DrinkGlass spec={{ ...spec, cup: k }} scale={.95 / Math.max(1, vesselOf({ ...spec, cup: 'glass' }).h)} max={max} /></button>)}
        </div>
        <div class="cup-do">
          <button class="steel-btn big" onClick={() => leave(() => setCup(d.id, cup))}>{t('cup_use')}</button>
          <button class="cup-every" onClick={() => leave(() => setCupForAll(cup))}>{t('cup_every')}</button>
        </div>
      </section>
    </main>
  );
}
