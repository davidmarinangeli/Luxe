// The cups: every one on its shelf, and the one you are looking at on the counter. Tap one and it comes off the shelf, turns once round
// itself in the air and lands full, while the other goes back to its place. Using one puts it back under the spouts.
import { useEffect, useLayoutEffect, useRef, useState } from 'preact/hooks';
import { t } from '../i18n';
import type { Drink } from '../machine';
import { DrinkGlass, glassOf } from '../glass';
import { vesselOf } from '../glassart';
import { CUPS, type Cup } from '../cups';
import { warm, warmShelf } from '../pots';
import { GLOW, cupPen, lerp, ss, type Pose } from '../cupturn';
import { cupOf, flight, setCup, setCupForAll } from '../cupchoice';
import { mountCoffeeScene } from '../coffeescene';
import { chime } from '../sound';
import { useDark } from '../theme';
import { useDock } from '../ui';
import { sceneGeo } from './brewscene';

const FLY = 820, TAKE = 1500, LAND = .5, BACK = 520, TURN = 1300, ROUND = Math.PI * 2;
/** A frame longer than this, on average, is a phone that needs less to do; it is remembered until the app is opened again. */
const LONG = 26; let slow = false;
interface Spot { x: number; y: number; unit: number }

export function CupPicker({ d }: { d: Drink }) {
  const dark = useDark(), dock = useDock(), was = useRef(cupOf(d.id)).current;
  const [cup, show] = useState<Cup>(was);
  /** The places on the shelves that are empty: the cup on the counter's, and the one still flying back to it. */
  const [out, setOut] = useState<Cup[]>([was]);
  const [moving, setMoving] = useState(!!flight.from);
  const room = useRef<HTMLCanvasElement>(null), air = useRef<HTMLCanvasElement>(null), hit = useRef<HTMLButtonElement>(null), shelves = useRef<HTMLDivElement>(null);
  /** What the loop reads. */
  const st = useRef({ cup: was, from: null as Spot | null, at: -1e9, turned: -1e9, now: null as Spot | null, back: [] as { cup: Cup; from: Spot; to: Spot; at: number; pen: ReturnType<typeof cupPen> }[], want: null as Cup | null, home: 0, done: () => {} }).current;
  const spec = glassOf(d), cell = Math.min(96, (dock ? Math.min(560, Math.max(372, innerWidth * .4)) : innerWidth - 24) / 6), max = cell * .98, size = cell / 60 / Math.max(1, vesselOf({ ...spec, cup: 'glass' }).h);

  /** Half a rim's width on the counter, in dots. */
  const dots = useRef(200);
  // The shelves fill one cup after another, each as soon as it is painted.
  const [filled, fill] = useState(0);
  const [sheet, setSheet] = useState(false);
  useEffect(() => { let on = true; warmShelf().then(() => on && setSheet(true)); return () => { on = false; st.want = null; }; }, []);
  useEffect(() => { if (!sheet || moving || filled >= CUPS.length) return; const id = requestAnimationFrame(() => fill(filled + 1)); return () => cancelAnimationFrame(id); }, [sheet, moving, filled]);

  /** Where a cup stands on its shelf, as the loop sees it. */
  const place = (c: Cup): Spot => {
    const b = shelves.current!.querySelector<HTMLElement>(`[data-cup=${c}] .cup-art`)!.getBoundingClientRect(), o = air.current!.getBoundingClientRect(), v = vesselOf({ ...spec, cup: c });
    return { x: b.left + b.width / 2 - o.left, y: b.bottom - 7 - o.top, unit: 46 * Math.min(size, max / (46 * v.h * v.ratio * (1 + 2 * v.side))) };
  };
  const take = async (c: Cup) => {
    if (st.home) return; if (c === st.cup) { st.want = null; spin(); return; }
    st.want = c; await warm(c, dots.current); // its large skin first; on a slow line it flies with the small one
    if (st.want !== c || st.home) return; st.want = null;
    const now = performance.now(); if (st.now) st.back.push({ cup: st.cup, from: st.now, to: place(st.cup), at: now, pen: cupPen() });
    // changed your mind while it flew back: it starts from its place
    st.back = st.back.filter((b) => b.cup !== c); st.from = place(c); st.cup = c; st.at = now; st.turned = -1e9;
    show(c); setOut([c, ...st.back.map((b) => b.cup)]);
  };
  const spin = () => { const now = performance.now(); if (st.home || now - st.at < TAKE || now - st.turned < TURN) return; st.turned = now; chime('dial'); };
  const leave = (save: () => void) => { if (st.home) return; save(); st.done = () => { flight.back = !!flight.from; history.back(); }; if (flight.from) { setMoving(true); st.home = performance.now(); } else st.done(); };

  useLayoutEffect(() => {
    const c = room.current!, a = air.current!, box = c.getBoundingClientRect(), w = c.clientWidth, h = c.clientHeight, x = c.getContext('2d')!, y = a.getContext('2d')!, pen = cupPen();
    // The room is all soft light, so a slow phone paints it with fewer dots, and the cup with a few less.
    const dpr = devicePixelRatio || 1, fineOf = () => Math.min(slow ? 1.8 : w * h > 1.6e6 ? 1.5 : 3, dpr), size2 = (k: HTMLCanvasElement, q: CanvasRenderingContext2D, r: number) => { k.width = Math.round(w * r); k.height = Math.round(h * r); q.setTransform(r, 0, 0, r, 0, 0); };
    let light = slow; const fit = () => { light = slow; size2(c, x, Math.min(slow ? 1 : 2, dpr)); size2(a, y, fineOf()); }; fit();
    const calm = matchMedia('(prefers-reduced-motion: reduce)').matches;
    // One size for all: the tallest and the widest fit.
    const all = CUPS.map((k) => vesselOf({ ...spec, cup: k })), high = Math.max(...all.map((v) => v.h)), wide = Math.max(...all.map((v) => v.h * v.ratio * (1 + 2 * v.side)));
    const words = c.parentElement!.querySelector<HTMLElement>('.cup-words')!, right = words.offsetLeft + words.offsetWidth + 14, top = words.offsetTop, up = Math.min(h * .36 / high, (top - 84) / (high + .14), w * .8 / wide);
    const here = dock ? { x: (right + w) / 2, y: h * .8, unit: Math.min(h * .62 / high, (w - right - 30) / wide) } : { x: w * .5, y: top - 14 - up * .14, unit: up };
    const b = hit.current!.style; b.left = `${here.x - here.unit * wide / 2}px`; b.top = `${here.y - here.unit * high}px`; b.width = `${here.unit * wide}px`; b.height = `${here.unit * high + 16}px`;
    dots.current = here.unit * .6 * fineOf();
    const from = flight.from && { x: flight.from.x - box.left, y: flight.from.y - box.top, unit: flight.from.unit };
    // The machine as it stood on the screen before, ready to draw back.
    let rig: HTMLCanvasElement | null = null, rigH = 0;
    if (from) { rig = document.createElement('canvas'); const v = vesselOf(spec), geo = sceneGeo(from, from.unit * v.h); rigH = geo.spoutY + from.unit * .1; mountCoffeeScene({ back: rig, front: document.createElement('canvas'), w, h, dark, snow: false, rig: true, geo }).still(); }
    const puff = document.createElement('canvas'); puff.width = puff.height = 64; { const p = puff.getContext('2d')!, g = p.createRadialGradient(32, 32, 0, 32, 32, 32); g.addColorStop(0, dark ? 'rgba(222,228,234,1)' : 'rgba(255,255,255,1)'); g.addColorStop(1, 'rgba(255,255,255,0)'); p.fillStyle = g; p.fillRect(0, 0, 64, 64); }
    const mirror = document.createElement('canvas'), m = mirror.getContext('2d')!;
    let raf = 0, t0 = 0, last: ReturnType<typeof pen> | null = null, tone = [...GLOW[st.cup]], down = true, painted = '', before = 0, frames = 0, long = 0, odd = false;
    const frame = (now: number) => {
      raf = requestAnimationFrame(frame); t0 ||= now; const gap = now - before; before = now;
      const inn = calm || !from ? 1 : ss(0, 1, (now - t0) / FLY), gone = st.home ? ss(0, 1, (now - st.home) / FLY) : 0, e = from ? inn * (1 - gone) : 1;
      if (st.home && (gone >= 1 || calm)) { cancelAnimationFrame(raf); st.done(); return; }
      let s: Pose = from ? { x: lerp(from.x, here.x, e), y: lerp(from.y, here.y, e), unit: lerp(from.unit, here.unit, e) } : { ...here };
      // Off the shelf: up in an arc and a little too near, once round itself, down on the counter, and its light goes up it.
      const p = calm || !st.from ? 1 : Math.min(1, Math.max(0, (now - st.at) / TAKE)), land = Math.min(1, p / LAND), after = (p - LAND) * TAKE / 1000;
      if (p < 1 && st.from) {
        const go = 1 - Math.pow(1 - land, 2.6), arc = Math.sin(Math.PI * Math.min(1, land)), unit = lerp(st.from.unit, s.unit, ss(0, .8, land)) * (1 + .1 * arc * ss(.3, .8, land));
        s = { x: lerp(st.from.x, s.x, go), y: lerp(st.from.y, s.y, go) - arc * here.unit * (.24 + .2 * ss(.4, .9, land)), unit };
        s.spin = -ROUND * 1.0 * Math.pow(1 - ss(0, .8, p), 1.5);
        if (after > 0) { s.y -= Math.abs(Math.sin(after * 11)) * Math.exp(-after * 9) * here.unit * .05; s.bob = Math.sin(after * 16) * .03 * Math.exp(-after * 5); s.ring = ss(.02, .62, after); }
        down = land >= 1 ? (down || (chime('dial'), navigator.vibrate?.(12), true)) : false;
      }
      const q = (now - st.turned) / TURN; if (q < 1 && !calm) { s.spin = -ROUND * (1 - ss(0, 1, q)); s.y -= Math.sin(Math.PI * q) * here.unit * .05; s.bob = Math.sin(q * 20) * .012 * Math.sin(Math.PI * q); }
      if (Math.abs(s.spin ?? 0) < .002) s.spin = 0; st.now = s;
      GLOW[st.cup].forEach((v, i) => { tone[i] += (v - tone[i]) * .07; });
      // At rest only the steam moves: every second frame is enough for it, and the room behind stays as it is.
      const rest = p >= 1 && q >= 1 && inn >= 1 && !gone && !st.back.length;
      if (!rest && gap < 400) { frames++; long += gap; if (!slow && frames > 20 && long / frames > LONG) slow = true; }
      if (rest && light !== slow) { fit(); dots.current = here.unit * .6 * fineOf(); painted = ''; }
      if (rest && painted && (odd = !odd)) return;
      const [cr, cg, cb] = tone.map(Math.round), floor = from ? lerp(from.y, here.y, e) : here.y, u = from ? lerp(from.unit, here.unit, e) : here.unit, cx = from ? lerp(from.x, here.x, e) : here.x, ground = floor - u * .22, lift = p < LAND ? 1 : Math.max(0, floor - s.y) / here.unit;
      const scene = rest ? [cr, cg, cb, st.cup, last?.key].join() : '';
      if (!scene || scene !== painted) {
      painted = scene;
      // the room: a spot on the cup in its own light, and the counter it stands on
      let g = x.createRadialGradient(w * .72, -h * .1, 0, w * .72, -h * .1, Math.max(w, h));
      (dark ? [[0, '#30353a'], [.46, '#171a1d'], [1, '#0c0e10']] : [[0, '#ffffff'], [.48, '#eceef0'], [1, '#d6dbdf']]).forEach(([k, v]) => g.addColorStop(k as number, v as string)); x.fillStyle = g; x.fillRect(0, 0, w, h);
      if (dark) { x.fillStyle = `rgba(8,10,12,${.55 * e})`; x.fillRect(0, 0, w, h); }
      const big = u * lerp(1.7, 2.5, e); g = x.createRadialGradient(cx, floor - u * .5, 0, cx, floor - u * .5, big); g.addColorStop(0, `rgba(${cr},${cg},${cb},${dark ? .34 : .5})`); g.addColorStop(.5, `rgba(${cr},${cg},${cb},${dark ? .1 : .16})`); g.addColorStop(1, `rgba(${cr},${cg},${cb},0)`); x.fillStyle = g; x.fillRect(0, 0, w, h);
      g = x.createLinearGradient(0, ground, 0, h); (dark ? [[0, 'rgba(255,255,255,.1)'], [.12, 'rgba(255,255,255,.045)'], [1, 'rgba(0,0,0,.35)']] : [[0, 'rgba(255,255,255,.95)'], [.12, 'rgba(238,241,243,.9)'], [1, 'rgba(202,209,215,.9)']]).forEach(([k, v]) => g.addColorStop(k as number, v as string)); x.fillStyle = g; x.fillRect(0, ground, w, h - ground);
      x.fillStyle = dark ? 'rgba(255,255,255,.22)' : 'rgba(60,76,90,.2)'; x.fillRect(0, ground, w, 1);
      // its light on the counter, and the ring that runs out over it when a cup comes down
      x.save(); x.translate(cx, floor + u * .06); x.scale(u * 1.5, u * .2); g = x.createRadialGradient(0, 0, 0, 0, 0, 1); g.addColorStop(0, `rgba(${cr},${cg},${cb},${.4 * e * (1 - ss(0, .5, lift))})`); g.addColorStop(1, `rgba(${cr},${cg},${cb},0)`); x.fillStyle = g; x.fillRect(-1, -1, 2, 2); x.restore();
      if (p < 1 && after > 0) { const k = ss(0, .55, after), al = (1 - k) * .8; [[.05, .3], [.014, 1]].forEach(([lw, v]) => { x.strokeStyle = `rgba(${cr},${cg},${cb},${al * v})`; x.lineWidth = Math.max(1, u * lw * (1 - k * .6)); x.beginPath(); x.ellipse(cx, floor - u * .05, u * lerp(.5, 1.7, k), u * lerp(.07, .24, k), 0, 0, ROUND); x.stroke(); }); }
      if (rig && e < 1) x.drawImage(rig, 0, -rigH * ss(0, .8, e) * 1.05, w, h);
      // the polished counter gives it back, faintly
      if (last && e > .3 && lift < .06) { const f = last.h - last.foot, tall = Math.ceil(u * .36); mirror.width = last.w; mirror.height = tall; const v = vesselOf({ ...spec, cup: st.cup }), plate = st.cup === 'porcelain', half = s.unit * v.h * v.ratio * (plate ? .5 + v.side : .5), arch = half * (plate ? .2 : .5); m.save(); m.beginPath(); m.ellipse(last.w / 2, arch, half, arch, 0, Math.PI, 0); m.rect(0, arch, last.w, tall); m.clip(); /* the cup or its saucer, not the shadow */ m.scale(1, -1); m.drawImage(last.layer, 0, -f, last.w, last.h); m.restore(); m.globalCompositeOperation = 'destination-in'; const k = m.createLinearGradient(0, 0, 0, tall); k.addColorStop(0, '#000'); k.addColorStop(1, 'rgba(0,0,0,0)'); m.fillStyle = k; m.fillRect(0, 0, last.w, tall); x.globalAlpha = (dark ? .3 : .22) * ss(.3, 1, e) * (1 - lift / .06); x.drawImage(mirror, last.x, last.y + f - u * .01); x.globalAlpha = 1; }
      }
      y.clearRect(0, 0, w, h);
      if (st.back.length) {
        const there = st.back.filter((k) => now - k.at >= (calm ? 0 : BACK)); if (there.length) { st.back = st.back.filter((k) => !there.includes(k)); setOut([st.cup, ...st.back.map((k) => k.cup)]); }
        st.back.forEach((k) => { const v = Math.min(1, (now - k.at) / BACK), z = ss(0, 1, v); k.pen(y, spec, k.cup, dark, { x: lerp(k.from.x, k.to.x, z), y: lerp(k.from.y, k.to.y, z * z * .6 + z * .4) - Math.sin(Math.PI * v) * here.unit * .12, unit: lerp(k.from.unit, k.to.unit, ss(0, .85, v)) }); });
      }
      last = pen(y, spec, st.cup, dark, s);
      if (spec.hot && !calm && p >= LAND) { const v = vesselOf({ ...spec, cup: st.cup }), rim = s.y - s.unit * v.h, k0 = p < 1 ? ss(LAND, 1, p) : 1; y.save(); if (dark) y.globalCompositeOperation = 'screen'; for (let i = 0; i < 9; i++) { const k = (now / 6400 + i / 9) % 1, z = s.unit * (.2 + k * .5); y.globalAlpha = Math.sin(Math.pow(k, .6) * Math.PI) * (dark ? .1 : .42) * k0; y.drawImage(puff, s.x + Math.sin(i * 2.6) * s.unit * v.h * v.ratio * .26 + Math.sin(k * 5 + i) * s.unit * .08 * k - z / 2, rim - k * s.unit * .95 - z, z, z * 2); } y.restore(); }
      if (inn >= 1 && !st.home && moving) setMoving(false);
    };
    raf = requestAnimationFrame(frame);
    return () => cancelAnimationFrame(raf);
  }, [dark, dock]);

  return (
    <main class={`cup-stage ${moving ? 'moving' : ''}`}>
      <canvas ref={room} aria-hidden="true" />
      <button class="cup-hit" ref={hit} aria-label={t('cup_tap')} onClick={spin} />
      <section class="cup-words">
        <h1 class="h swap" key={cup} aria-live="polite">{t(`cup_${cup}`)}</h1>
        <div class="cup-shelves" ref={shelves} role="group" aria-label={t('cup_title')}>
          {CUPS.map((k, i) => <button key={k} data-cup={k} class={out.includes(k) ? 'out' : ''} aria-pressed={k === cup} aria-label={t(`cup_${k}`)} disabled={i >= filled} onClick={() => take(k)}>{i < filled ? <DrinkGlass spec={{ ...spec, cup: k }} scale={size} max={max} /> : null}</button>)}
        </div>
        <div class="cup-do">
          <button class="steel-btn big" onClick={() => leave(() => setCup(d.id, cup))}>{t('cup_use')}</button>
          <button class="cup-every" onClick={() => leave(() => setCupForAll(cup))}>{t('cup_every')}</button>
        </div>
      </section>
      <canvas class="cup-air" ref={air} aria-hidden="true" />
    </main>
  );
}
