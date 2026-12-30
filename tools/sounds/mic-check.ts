// Every sound of a folder of WAVs (chimes.py) through the detectors the app listens with, at five levels, alone and
// under a simulated pump, grinder and machine beep: a sound must never look like the machine, nor hide it.
// Usage: cd web && npx vite-node ../tools/sounds/mic-check.ts <wav dir>. "x7" plays it seven times in a row.
import { BeepDetector, GrindDetector } from '../../web/src/grind';
import { PumpDetector, RATE } from '../../web/src/pump';
import { readdirSync, readFileSync } from 'node:fs';
const dir = process.argv[2];
const read = (p: string) => { // 48k -> 16k, mean of 3 samples
  const b = readFileSync(p); const a = new Int16Array(b.buffer.slice(b.byteOffset + 44, b.byteOffset + b.length - ((b.length - 44) % 2)));
  return Float64Array.from({ length: Math.floor(a.length / 3) }, (_, i) => (a[3 * i] + a[3 * i + 1] + a[3 * i + 2]) / 3 / 32768);
};
let seed = 1; const rnd = () => ((seed = (seed * 16807) % 2147483647) / 2147483647) * 2 - 1;
type Src = (i: number) => number; const S = RATE;
function run(chime: Float64Array | null, gain: number, extra: Src, repeat = false) {
  seed = 1; const N = 14 * S; const buf = new Int16Array(N);
  for (let i = 0; i < N; i++) {
    let v = rnd() * 0.002 + extra(i);
    if (chime) for (const at of repeat ? [5, 5.4, 5.8, 6.2, 6.6, 7, 7.4] : [5]) { const k = i - at * S; if (k >= 0 && k < chime.length) v += chime[k] * gain; }
    buf[i] = Math.max(-1, Math.min(1, v)) * 32767;
  }
  const ev: Record<string, number[]> = { pump: [], grind: [], beep: [] };
  const p = new PumpDetector(50, (_o, s) => ev.pump.push(s / S)), p60 = new PumpDetector(60, (_o, s) => ev.pump.push(s / S));
  const g = new GrindDetector((_o, s) => ev.grind.push(s / S)), b = new BeepDetector((s) => ev.beep.push(s / S));
  const use60 = extra === none; for (const d of use60 ? [p, p60, g, b] : [p, g, b]) d.feed(buf);
  return ev;
}
const none: Src = () => 0;
const on = (i: number, a: number, z: number) => i >= a * S && i < z * S;
const pump: Src = (i) => on(i, 5.1, 9) ? 0.05 * Math.sin(2 * Math.PI * 50 * i / S) : 0;
let prev = 0; const grind: Src = (i) => { const r = Math.random() * 2 - 1; const y = r - prev * .3; prev = r; return on(i, 5.1, 9) ? 0.08 * y : 0; };
const beep: Src = (i) => on(i, 5.1, 5.6) ? 0.05 * Math.sin(2 * Math.PI * 4065 * i / S) : 0;
const base = { pump: run(null, 0, pump).pump, grind: run(null, 0, grind).grind, beep: run(null, 0, beep).beep };
console.log('no sound', base);
let bad = 0, n = 0; const worst = { pump: 0, grind: 0 }; const missed: string[] = [], beepMiss: Record<string, string[]> = {};
for (const f of readdirSync(dir).filter((x) => x.endsWith('.wav')).sort()) {
  const c = read(`${dir}/${f}`);
  for (const gain of [.03, .1, .3, 1, 3]) {
    for (const rep of [false, true]) { n++; const e = run(c, gain, none, rep); if (e.pump.length + e.grind.length + e.beep.length) { bad++; console.log('FALSE', f, gain, rep ? 'x7' : '', JSON.stringify(e)); } }
    const a = run(c, gain, pump), g = run(c, gain, grind), b = run(c, gain, beep);
    if (a.pump.length !== 2) missed.push(`pump ${f} x${gain} ${a.pump}`); else worst.pump = Math.max(worst.pump, Math.abs(a.pump[0] - base.pump[0]), Math.abs(a.pump[1] - base.pump[1]));
    if (g.grind.length !== 2) missed.push(`grind ${f} x${gain} ${g.grind}`); else worst.grind = Math.max(worst.grind, Math.abs(g.grind[0] - base.grind[0]), Math.abs(g.grind[1] - base.grind[1]));
    if (b.beep.length !== 1) (beepMiss[gain] ??= []).push(f.replace('.wav', ''));
  }
}
console.log({ runs: n, false: bad, worst, missed, beepMiss });
