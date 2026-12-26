// The drink drawn from its layers: a clear glass seen slightly from above. The same GlassSpec feeds it for the
// machine's drinks, every recipe and the owner's custom drinks, so a new drink has its picture as soon as it is saved.
import { useEffect, useRef, useState } from 'preact/hooks';
import type { GlassSpec, Topping } from './glass';

const hex = (c: string): [number, number, number] => {
  if (c.startsWith('#')) return [1, 3, 5].map((i) => parseInt(c.slice(i, i + 2), 16)) as [number, number, number];
  const m = c.match(/[\d.]+/g)!.map(Number); return [m[0], m[1], m[2]];
};
const mix = (a: string, b: string, k: number) => { const [p, q] = [hex(a), hex(b)]; return `rgb(${p.map((v, i) => Math.round(v + (q[i] - v) * k)).join(',')})`; };
const lum = (c: string) => { const [r, g, b] = hex(c); return (r * .3 + g * .59 + b * .11) / 255; };
let uid = 0;

/** The layers pour in one after the other: the first fills from the floor of the glass, then the next on top of it. */
function usePour(target: number[], animate: boolean): number[] {
  const cur = useRef(animate && !calm() ? target.map(() => 0) : target);
  const goal = useRef(target); goal.current = target;
  const [, tick] = useState(0);
  const key = target.map((t) => t.toFixed(3)).join();
  useEffect(() => {
    if (!animate || calm()) { cur.current = target; tick((n) => n + 1); return; }
    const wait = cur.current.every((x) => !x) ? 300 : 0; // the stream has to reach the glass first
    let raf = 0, last = performance.now() + wait;
    const step = (now: number) => {
      if (now < last) { raf = requestAnimationFrame(step); return; }
      const dt = Math.min(.05, (now - last) / 1000); last = now;
      const g = goal.current, c = g.map((_, i) => cur.current[i] ?? 0);
      const left = g.reduce((a, t, i) => a + Math.abs(t - c[i]), 0);
      let q = Math.max(.35, left * 3) * dt;
      for (let i = c.length - 1; i >= 0 && q > 0; i--) if (c[i] > g[i]) { const d = Math.min(q, c[i] - g[i]); c[i] -= d; q -= d; }
      for (let i = 0; i < c.length && q > 0; i++) if (c[i] < g[i]) { const d = Math.min(q, g[i] - c[i]); c[i] += d; q -= d; }
      cur.current = c; tick((n) => n + 1);
      if (c.some((x, i) => Math.abs(x - g[i]) > .001)) raf = requestAnimationFrame(step);
    };
    raf = requestAnimationFrame(step);
    return () => cancelAnimationFrame(raf);
  }, [key, animate]);
  return target.map((_, i) => cur.current[i] ?? 0);
}
const calm = () => typeof matchMedia !== 'undefined' && matchMedia('(prefers-reduced-motion: reduce)').matches;
const rnd = (i: number, k = .618034, o = .13) => (o + i * k) % 1;

/** Half-width of the inside at height t (0 bottom … 1 rim), as a share of the rim's half-width. */
const SHAPE: Record<string, (t: number) => number> = {
  cup: (t) => .50 + .50 * Math.pow(Math.min(1, t * 1.04), .42),
  mug: (t) => .86 + .14 * Math.pow(t, .5),
  tall: (t) => .70 + .30 * Math.pow(t, .8),
  tumbler: (t) => .84 + .16 * t,
};

/** The free half-width inside the glass at height [t] above its floor, and that height, both in the glass's own units. */
export const inside = ({ vessel, w, h }: GlassSpec, t: number) => {
  const base = vessel === 'cup' ? h * .09 : h * .075;
  return { half: (w / 2 - Math.max(1.5, w * .035)) * SHAPE[vessel](t), up: base + (h - base) * t };
};

export function GlassArt({ spec, scale = 1, fills, glowAt = -1, live = false, steam }: { spec: GlassSpec; scale?: number; fills?: number[]; glowAt?: number; pour?: boolean; live?: boolean; steam?: boolean }) {
  const [id] = useState(() => `ga${uid++}`);
  const q = usePour(spec.layers.map((_, i) => (fills ? Math.max(0, Math.min(1, fills[i])) : 1)), live);
  const { w, h } = spec;
  const cx = w / 2, R = w / 2, k = .13, wall = Math.max(1.5, w * .035), base = spec.vessel === 'cup' ? h * .09 : h * .075;
  const shape = SHAPE[spec.vessel];
  const N = 26;
  const side = (r0: number, y0: number, y1: number, grow = 0) => Array.from({ length: N + 1 }, (_, i) => { const t = i / N; return [r0 * shape(t) + grow, y0 + (y1 - y0) * t] as const; });
  // Outside silhouette and the inside where the drink sits (y: h = floor, 0 = rim).
  const path = (pts: readonly (readonly [number, number])[], bottomRy: number) => {
    const L = pts.map(([r, y]) => `${(cx - r).toFixed(2)} ${y.toFixed(2)}`), Rr = [...pts].reverse().map(([r, y]) => `${(cx + r).toFixed(2)} ${y.toFixed(2)}`);
    const b = pts[0];
    return `M${[...L].reverse().join(' L')} A${b[0]} ${bottomRy} 0 0 0 ${cx + b[0]} ${b[1]} L${[...Rr].reverse().join(' L')}`;
  };
  const outer = side(R, h, 0), inner = side(R - wall, h - base, 0);
  const rAt = (y: number) => { const t = Math.max(0, Math.min(1, (h - base - y) / (h - base))); return (R - wall) * shape(t); };
  const room = h - base;
  const on = spec.layers.map((ly, i) => ly.f * q[i]);
  const total = on.reduce((a, b) => a + b, 0);
  const surf = h - base - total * room * 1.06;
  // One gradient over the whole drink, its stops softened where two layers meet, so they run into each other.
  const stops: [number, string][] = [];
  let acc = 0;
  const vis = spec.layers.map((l, i) => ({ l, f: on[i] })).filter((x) => x.f > .001);
  vis.forEach(({ l, f }, i) => {
    const a = acc / total, b = (acc + f) / total, soft = Math.min((b - a) * .42, l.color === '#F7F2EA' ? .025 : .07);
    const c = l.color.startsWith('#') ? l.color : mix(l.color, '#93a4ad', .25);
    const warm = lum(c) < .3 ? mix(c, '#7a3d16', .22) : c;
    stops.push([i ? a + soft : 0, i ? c : mix(c, '#000000', .12)], [(a + b) / 2, warm], [i < vis.length - 1 ? b - soft : 1, c]);
    acc += f;
  });
  const topL = vis[vis.length - 1]?.l;
  const top = topL ? (topL.color.startsWith('#') ? topL.color : mix(topL.color, '#93a4ad', .25)) : '#000';
  const foam = topL && lum(top) > .8, hasCoffee = spec.layers.some((l) => lum(l.color) < .35);
  const rs = rAt(surf), ry = rs * k * (1 + .15 * Math.min(1, total * 3));
  const ice = vis.some((x) => x.l.ice);
  const handle = spec.vessel === 'mug' || (spec.vessel === 'cup' && w > 50);
  const pad = 26, outW = handle ? w * 1.34 : w;
  const pendingTop = h - base - spec.layers.reduce((a, l) => a + l.f, 0) * room * 1.06;
  const full = q.every((f) => f > .985);
  const hot = (steam ?? spec.hot) && (fills ? total > .05 : full);
  let py = surf;
  return (
    <svg class="glass-svg ga" width={outW * scale} height={(h + pad * 1.6) * scale} viewBox={`0 ${-pad} ${outW} ${h + pad * 1.6}`} aria-hidden="true">
      <defs>
        <clipPath id={`${id}i`}><path d={`${path(inner, (R - wall) * shape(0) * k)} Z`} /></clipPath>
        <clipPath id={`${id}l`}><path d={`M${cx - rs} ${surf} A${rs} ${ry} 0 0 0 ${cx + rs} ${surf} L${w + 4} ${h + 4} L-4 ${h + 4} Z`} /></clipPath>
        <linearGradient id={`${id}d`} x1="0" x2="0" y1="1" y2="0">{stops.map(([o, c]) => <stop offset={o} stop-color={c} />)}</linearGradient>
        <linearGradient id={`${id}s`} x1="0" x2="1"><stop offset="0" stop-color="#000" stop-opacity=".55" /><stop offset=".10" stop-color="#000" stop-opacity=".22" /><stop offset=".26" stop-color="#fff" stop-opacity=".10" /><stop offset=".5" stop-opacity="0" /><stop offset=".84" stop-color="#000" stop-opacity=".24" /><stop offset=".95" stop-color="#ffb867" stop-opacity=".20" /><stop offset="1" stop-color="#000" stop-opacity=".5" /></linearGradient>
        <linearGradient id={`${id}g`} x1="0" x2="1"><stop offset="0" stop-color="#fff" stop-opacity=".42" /><stop offset=".07" stop-color="#fff" stop-opacity=".07" /><stop offset=".5" stop-color="#fff" stop-opacity=".02" /><stop offset=".9" stop-color="#fff" stop-opacity=".07" /><stop offset="1" stop-color="#ffdcb0" stop-opacity=".45" /></linearGradient>
        <linearGradient id={`${id}h`} x1="0" x2="0" y1="0" y2="1"><stop offset="0" stop-color="#fff" stop-opacity=".85" /><stop offset=".55" stop-color="#fff" stop-opacity=".35" /><stop offset="1" stop-color="#fff" stop-opacity="0" /></linearGradient>
        <linearGradient id={`${id}b`} x1="0" x2="0" y1="0" y2="1"><stop offset="0" stop-color="#fff" stop-opacity=".30" /><stop offset=".45" stop-color="#fff" stop-opacity=".05" /><stop offset="1" stop-color="#fff" stop-opacity=".38" /></linearGradient>
        <radialGradient id={`${id}t`} cx=".45" cy=".4" r=".62">
          {foam && hasCoffee ? <><stop offset="0" stop-color={mix(top, '#ffffff', .4)} /><stop offset=".62" stop-color={top} /><stop offset=".80" stop-color="#D9A871" /><stop offset="1" stop-color="#8A5529" /></>
            : lum(top) < .35 ? <><stop offset="0" stop-color={mix(top, '#c98a4b', .28)} /><stop offset="1" stop-color={mix(top, '#000000', .25)} /></>
              : <><stop offset="0" stop-color={mix(top, '#ffffff', .28)} /><stop offset="1" stop-color={mix(top, '#000000', .18)} /></>}
        </radialGradient>
        <radialGradient id={`${id}f`}><stop offset="0" stop-color="#000" stop-opacity=".6" /><stop offset="1" stop-color="#000" stop-opacity="0" /></radialGradient>
      </defs>
      <ellipse class="ga-shadow" cx={cx + w * .06} cy={h + 1} rx={R * shape(0) * 1.45} ry={R * k * 1.35} fill={`url(#${id}f)`} />
      {/* the back of the rim, behind the drink */}
      <ellipse cx={cx} cy={0} rx={R - .6} ry={R * k} fill="rgba(255,255,255,.05)" stroke="var(--ga-edge)" stroke-opacity=".8" stroke-width={1} />
      <path d={`${path(outer, R * shape(0) * k)} Z`} fill={`url(#${id}g)`} />
      <g clip-path={`url(#${id}i)`}>
        {total > .001 ? (
          <g clip-path={`url(#${id}l)`}>
            <g>
              <rect x={-2} y={surf - ry} width={w + 4} height={h - base - surf + ry * 2 + 6} fill={`url(#${id}d)`} class="ga-drink" />
              {ice ? Array.from({ length: Math.min(5, 2 + Math.floor((h - base - surf) / 12)) }, (_, i) => {
                const s = w * .27, x = cx + (rnd(i, .618, .2) - .5) * w * .52, y = surf + s * .55 + (i * s * .66);
                return y > h - base - s * .5 ? null : <Cube x={x} y={y} s={s} a={-24 + 52 * rnd(i, .37, .4)} />;
              }) : null}
              {foam ? Array.from({ length: 16 }, (_, i) => <circle cx={w * rnd(i)} cy={surf + ry + 2 + 5 * rnd(i, .414, .3)} r={.35 + .5 * rnd(i, .27, .1)} fill="#fff" fill-opacity=".55" stroke="#b9a88c" stroke-opacity=".25" stroke-width=".2" />) : null}
              <rect x={-2} y={surf - ry} width={w + 4} height={h} fill={`url(#${id}s)`} />
            </g>
          </g>
        ) : null}
        {fills ? spec.layers.map((ly, i) => {
          const f = ly.f * (1 - q[i]);
          if (f * room < 2) return null;
          const y1 = py - f * room * 1.06, r = rAt(y1), yb = py; py = y1;
          return <g class={i === glowAt ? 'ga-next' : 'ga-later'}><path d={`M${cx - rAt(yb)} ${yb} L${cx - r} ${y1} A${r} ${r * k} 0 0 0 ${cx + r} ${y1} L${cx + rAt(yb)} ${yb} A${rAt(yb)} ${rAt(yb) * k} 0 0 1 ${cx - rAt(yb)} ${yb} Z`} /></g>;
        }) : null}
      </g>
      {total > .001 ? (
        <g>
          <ellipse cx={cx} cy={surf} rx={rs - .2} ry={ry} fill={`url(#${id}t)`} />
          <ellipse cx={cx} cy={surf} rx={rs - .5} ry={ry - .25} fill="none" stroke="#fff" stroke-opacity=".35" stroke-width=".55" />
          {ice ? [-.36, .22].map((o, i) => <Cube x={cx + o * w * .8} y={surf - w * .015} s={w * .24} a={i ? 16 : -20} out />) : null}
        </g>
      ) : null}
      {full && spec.toppings?.length ? <Tops tops={spec.toppings} cx={cx} y={surf} r={rs} ry={ry} /> : null}
      {fills && !full ? <ellipse cx={cx} cy={pendingTop} rx={rAt(pendingTop)} ry={rAt(pendingTop) * k} fill="none" stroke="var(--ga-edge)" stroke-opacity=".4" stroke-width=".7" stroke-dasharray="2 2" /> : null}
      {/* thick base, wall lights and the front of the rim */}
      <path d={`M${cx - R * shape(0) + .4} ${h - base} A${R * shape(0)} ${R * shape(0) * k} 0 0 0 ${cx + R * shape(0) - .4} ${h - base} L${cx + R * shape(0) - .4} ${h} A${R * shape(0)} ${R * shape(0) * k} 0 0 1 ${cx - R * shape(0) + .4} ${h} Z`} fill={`url(#${id}b)`} />
      <path d={path(outer, R * shape(0) * k)} fill="none" stroke="var(--ga-edge)" stroke-opacity=".62" stroke-width={1} stroke-linejoin="round" />
      <path d={`M${outer.slice(5, 24).map(([r, y]) => `${(cx - r + w * .085).toFixed(2)} ${y.toFixed(2)}`).join(' L')}`} fill="none" stroke={`url(#${id}h)`} stroke-width={w * .055} stroke-linecap="round" />
      <path d={`M${outer.slice(7, 22).map(([r, y]) => `${(cx + r - w * .06).toFixed(2)} ${y.toFixed(2)}`).join(' L')}`} fill="none" stroke="#ffd9a6" stroke-opacity=".5" stroke-width={w * .02} stroke-linecap="round" />
      <path d={`M${cx - R + .5} 0 A${R - .5} ${R * k} 0 0 0 ${cx + R - .5} 0`} fill="none" stroke="#fff" stroke-opacity=".8" stroke-width={1.1} />
      {handle ? <Handle w={w} h={h} r={R * shape(.75)} cx={cx} /> : null}
      {hot ? <g class="steam"><path d={`M${cx - w * .1} ${Math.min(-2, surf - 6)} q -5 -9 0 -16 q 5 -7 0 -14`} /><path d={`M${cx + w * .12} ${Math.min(-2, surf - 6)} q 5 -9 0 -16 q -5 -7 0 -14`} /></g> : null}
    </svg>
  );
}

function Handle({ w, h, r, cx }: { w: number; h: number; r: number; cx: number }) {
  const d = `M${cx + r - 1} ${h * .2} C${cx + r + w * .34} ${h * .14} ${cx + r + w * .3} ${h * .7} ${cx + r * .93} ${h * .66}`;
  return <g fill="none" stroke-linecap="round"><path d={d} stroke="#fff" stroke-opacity=".2" stroke-width={w * .085} /><path d={d} stroke="var(--ga-edge)" stroke-opacity=".5" stroke-width={w * .085} style={{ mixBlendMode: 'screen' }} opacity=".35" /><path d={d} stroke="#fff" stroke-opacity=".75" stroke-width={w * .018} transform={`translate(${-w * .018} ${-w * .02})`} /></g>;
}

function Cube({ x, y, s, a, out }: { x: number; y: number; s: number; a: number; out?: boolean }) {
  const q = s / 2;
  return (
    <g transform={`translate(${x} ${y}) rotate(${a})`} opacity={out ? .95 : .62}>
      <rect x={-q} y={-q} width={s} height={s} rx={s * .2} fill="rgba(235,244,248,.30)" stroke="#fff" stroke-opacity=".6" stroke-width=".6" />
      <path d={`M${-q * .7} ${q * .5} L${-q * .55} ${-q * .55} L${q * .5} ${-q * .7}`} fill="none" stroke="#fff" stroke-opacity=".7" stroke-width=".8" stroke-linecap="round" stroke-linejoin="round" />
      <rect x={-q * .35} y={-q * .3} width={s * .5} height={s * .48} rx={s * .1} fill="rgba(255,255,255,.18)" />
    </g>
  );
}

/** Toppings lie on the surface, in its perspective. */
function Tops({ tops, cx, y, r, ry }: { tops: Topping[]; cx: number; y: number; r: number; ry: number }) {
  const cream = tops.includes('cream'), up = cream ? r * .62 : 0;
  const spots = (n: number, o = .1) => Array.from({ length: n }, (_, i) => { const t = 2 * Math.PI * rnd(i, .618, o), q = Math.sqrt(rnd(i, .414, o + .2)) * .82; return [cx + Math.cos(t) * q * r * (cream ? .7 : 1), y + Math.sin(t) * q * ry - up * (1 - q * q) * .9] as const; });
  return (
    <g>
      {cream ? [[.96, 0, .34], [.72, .24, .32], [.44, .46, .28], [.17, .64, .24]].map(([a, u, t]) => (
        <path d={`M${cx - r * a} ${y - r * u} C${cx - r * a * 1.08} ${y - r * (u + t)} ${cx + r * a * 1.08} ${y - r * (u + t * 1.15)} ${cx + r * a} ${y - r * u} C${cx + r * a * .7} ${y - r * u + ry * a * 1.1} ${cx - r * a * .7} ${y - r * u + ry * a * 1.1} ${cx - r * a} ${y - r * u} Z`} fill="#FBF6EE" stroke="#cdbfa9" stroke-opacity=".55" stroke-width=".5" />)) : null}
      {tops.map((t) => t === 'drizzle' ? <path d={Array.from({ length: 34 }, (_, i) => { const u = i / 33 * 2 - 1; return `${i ? 'L' : 'M'}${cx + u * r * .8} ${y - up * (1 - u * u) * .95 + Math.sin(i * 1.25) * ry * .55}`; }).join(' ')} fill="none" stroke="#A9641F" stroke-width="1.25" stroke-linecap="round" stroke-linejoin="round" />
        : t === 'cocoa' || t === 'cinnamon' ? spots(60).map(([a, b], i) => <circle cx={a} cy={b} r={.3 + .35 * rnd(i, .3)} fill={t === 'cocoa' ? '#3f2216' : '#9A5A2E'} fill-opacity=".8" />)
          : t === 'shavings' ? spots(13, .3).map(([a, b], i) => <rect x={a - 1.6} y={b - .5} width={3.2} height={1} rx=".5" fill="#3A2014" transform={`rotate(${-40 + 80 * rnd(i, .7)} ${a} ${b})`} />)
            : t === 'nuts' ? spots(14, .4).map(([a, b], i) => <ellipse cx={a} cy={b} rx="1.3" ry=".85" fill={i % 3 ? '#9DBB64' : '#6E8F3E'} transform={`rotate(${60 * rnd(i, .43) - 30} ${a} ${b})`} />) : null)}
    </g>
  );
}
