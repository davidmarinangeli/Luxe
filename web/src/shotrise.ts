// The shot, filling the screen: coffee rises with the seconds and its crema should stop inside the amber window. Made to be
// read from across the kitchen. The phone draws the same in ui/components/ShotRise.kt: change both.
export interface RiseNow { main: number | null; band: [number, number] | null; flow: boolean }

/** The seconds at the top of the screen, and where [s] seconds stand from the bottom, 0 to 1: the window ends at three quarters. */
export const riseMax = (band: [number, number] | null) => (band?.[1] ?? 30) * 1.34;
export const riseAt = (s: number, band: [number, number] | null) => Math.min(.97, Math.max(0, s / riseMax(band)));

const TAU = Math.PI * 2;
/** Where the coffee falls, clear of the words at the left. */
export const pourX = (w: number, h: number) => w * (w > h ? .7 : .78);

export function mountRise(cv: HTMLCanvasElement, now: () => RiseNow): { stop(): void } {
  const calm = matchMedia('(prefers-reduced-motion: reduce)').matches;
  const c = cv.getContext('2d')!;
  let w = 0, h = 0, t = 0, last = 0, raf = 0, level = -1, flow = 0, head = 0, glow = 0;
  const cloud = document.createElement('canvas'); cloud.width = cloud.height = 64;
  const k0 = cloud.getContext('2d')!, soft = k0.createRadialGradient(32, 32, 0, 32, 32, 32); soft.addColorStop(0, 'rgba(206,140,72,1)'); soft.addColorStop(1, 'rgba(206,140,72,0)'); k0.fillStyle = soft; k0.fillRect(0, 0, 64, 64);
  const size = () => { const d = Math.min(2, devicePixelRatio || 1); w = cv.clientWidth; h = cv.clientHeight; cv.width = Math.round(w * d); cv.height = Math.round(h * d); c.setTransform(d, 0, 0, d, 0, 0); };
  const seen = new ResizeObserver(() => { size(); if (calm) paint(0); }); seen.observe(cv); size();

  function paint(dt: number) {
    t += dt;
    const n = now(), want = n.main == null ? 0 : riseAt(n.main, n.band);
    level = level < 0 || calm ? want : level + (want - level) * Math.min(1, dt * 7);
    flow = Math.max(0, Math.min(1, flow + (n.flow ? dt * 4 : -dt * 3))); head = n.flow ? Math.min(1, head + dt * 2.6) : flow > 0 ? head : 0;
    const inside = !!n.band && n.main != null && n.main >= n.band[0] && n.main <= n.band[1];
    glow += ((inside ? 1 : 0) - glow) * Math.min(1, dt * 4 + (calm ? 1 : 0));
    const sy = h * (1 - level), px = pourX(w, h), gap = Math.min(24, w * .05);
    c.clearRect(0, 0, w, h);
    // the light behind, warmer once the coffee is where it should be
    const bg = c.createRadialGradient(px, h * .35, 0, px, h * .35, Math.max(w, h) * .8);
    bg.addColorStop(0, `rgba(${Math.round(58 + 76 * glow)},${Math.round(60 + 26 * glow)},${Math.round(62 - 26 * glow)},.75)`); bg.addColorStop(1, 'rgba(15,16,18,0)'); c.fillStyle = bg; c.fillRect(0, 0, w, h);
    if (n.band) { const a = h * (1 - riseAt(n.band[1], n.band)), b = h * (1 - riseAt(n.band[0], n.band)); c.fillStyle = `rgba(255,177,74,${.1 + .12 * glow})`; c.fillRect(0, a, w, b - a); }
    // the two streams
    if (flow > 0) [-1, 1].forEach((q) => {
      const x = px + q * gap, end = head * (sy + 6), g = c.createLinearGradient(x - 5, 0, x + 5, 0);
      g.addColorStop(0, '#4a210b'); g.addColorStop(.3, '#a65f25'); g.addColorStop(.52, '#e0a45c'); g.addColorStop(.75, '#99551f'); g.addColorStop(1, '#3d1a08');
      c.fillStyle = g; c.globalAlpha = Math.min(1, flow * 1.4); c.beginPath();
      for (let i = 0; i <= 16; i++) c.lineTo(x + Math.sin(i * .9 - t * 9 + q) * i * .05 - 4 + i * .1, end * i / 16);
      for (let i = 16; i >= 0; i--) c.lineTo(x + Math.sin(i * .9 - t * 9 + q) * i * .05 + 4 - i * .1, end * i / 16);
      c.fill(); c.globalAlpha = 1;
    });
    if (level > .002) {
      const wave = (x: number) => { const d = Math.abs(x - px) / (w * .22); return sy + Math.sin(x * .013 + t * 1.1) * 2.4 + Math.sin(x * .031 - t * 1.7) * 1.3 + flow * Math.sin(d * 9 - t * 7) * 3.4 * Math.exp(-d * 1.5); };
      const top = () => { c.beginPath(); c.moveTo(0, h); for (let x = 0; x <= w + 8; x += 8) c.lineTo(x, wave(x)); c.lineTo(w + 8, h); c.closePath(); };
      const g = c.createLinearGradient(0, sy, 0, h); g.addColorStop(0, '#7d4119'); g.addColorStop(.3, '#43200f'); g.addColorStop(1, '#170904'); c.fillStyle = g; top(); c.fill();
      c.save(); top(); c.clip();
      // coffee tumbling in under the streams
      if (flow > .05) for (let i = 0; i < 26; i++) {
        const k = (t * (.2 + (i % 5) * .04) + i * .137) % 1, r = 12 + (i % 4) * 8, x = px + (i % 2 ? gap : -gap) + Math.sin(i * 2.4 + t * .4) * (20 + 70 * k), y = sy + 16 + k * Math.min(h - sy, h * .5);
        c.globalAlpha = Math.sin(k * Math.PI) * .5 * (1 - k) * flow; c.drawImage(cloud, x - r * 2.4, y - r * 2, r * 4.8, r * 4);
      }
      c.globalAlpha = 1;
      const f = c.createLinearGradient(0, sy - 6, 0, sy + 40); f.addColorStop(0, '#e6ae69'); f.addColorStop(.32, '#c98743'); f.addColorStop(.6, 'rgba(150,82,34,.7)'); f.addColorStop(1, 'rgba(90,42,14,0)'); c.fillStyle = f; c.fillRect(0, sy - 10, w, 54);
      for (let i = 0; i < 30; i++) { const x = (i * .618 % 1) * w + Math.sin(t * .3 + i) * 5, y = wave(x) + 4 + (i * .37 % 1) * 9, r = .8 + (i * .27 % 1) * 2; c.fillStyle = 'rgba(255,232,196,.34)'; c.beginPath(); c.arc(x, y, r, 0, TAU); c.fill(); }
      c.restore();
      c.strokeStyle = 'rgba(255,226,180,.75)'; c.lineWidth = 1.4; c.beginPath(); for (let x = 0; x <= w + 8; x += 8) c.lineTo(x, wave(x)); c.stroke();
    }
    if (n.band) for (const s of n.band) { const y = Math.round(h * (1 - riseAt(s, n.band))); c.fillStyle = `rgba(255,190,100,${.75 + .25 * glow})`; c.fillRect(0, y - 1, w, 2); }
  }
  const loop = (ts: number) => { raf = requestAnimationFrame(loop); const dt = last ? Math.min(.05, (ts - last) / 1000) : .016; last = ts; paint(dt); };
  let id: ReturnType<typeof setInterval> | undefined;
  if (calm) { paint(0); id = setInterval(() => paint(0), 500); } else raf = requestAnimationFrame(loop);
  return { stop() { cancelAnimationFrame(raf); clearInterval(id); seen.disconnect(); } };
}
