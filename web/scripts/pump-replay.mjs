// Replays recorded shots through the pump ear (src/pump.ts, the same maths as PumpDetector.kt):
// `npm run replay:pump -- <wav or folder>… [--mains 60]`. Prints every pump run it hears, start and length in seconds,
// twice: as recorded, and with everything under 200 Hz cut away (24 dB an octave), as an iPhone may hear it.
// The dock's recordings: tools/dock/pull-audio.sh. 16 kHz mono 16-bit.
import { readFileSync, readdirSync, statSync } from 'node:fs';
import { basename, join } from 'node:path';
import { build } from 'esbuild';

const { outputFiles } = await build({ entryPoints: [new URL('../src/pump.ts', import.meta.url).pathname], bundle: true, format: 'esm', write: false });
const { PumpDetector, RATE } = await import(`data:text/javascript;base64,${Buffer.from(outputFiles[0].contents).toString('base64')}`);

const args = process.argv.slice(2), m = args.indexOf('--mains');
const mains = m < 0 ? 50 : Number(args.splice(m, 2)[1]);
const files = args.flatMap((a) => (statSync(a).isDirectory() ? readdirSync(a).filter((f) => f.endsWith('.wav')).sort().map((f) => join(a, f)) : [a]));

/** One Butterworth high-pass section (12 dB an octave). */
function highpass(x, hz, q) {
  const w = (2 * Math.PI * hz) / RATE, c = Math.cos(w), al = Math.sin(w) / (2 * q), a0 = 1 + al, b = (1 + c) / 2 / a0;
  let x1 = 0, x2 = 0, y1 = 0, y2 = 0;
  return x.map((v) => { const y = b * (v - 2 * x1 + x2) + (2 * c * y1 - (1 - al) * y2) / a0; x2 = x1; x1 = v; y2 = y1; y1 = y; return y; });
}
function runs(x) {
  const out = []; let from = null;
  const d = new PumpDetector(mains, (on, s) => { if (on) from = s / RATE; else { out.push(`${from.toFixed(1)} +${(s / RATE - from).toFixed(1)}`); from = null; } });
  for (let i = 0; i < x.length; i += 1600) d.feed(x.subarray(i, i + 1600));
  if (from != null) out.push(`${from.toFixed(1)} to the end`);
  return out.join(', ') || 'none';
}
for (const f of files) {
  const b = readFileSync(f).subarray(44), x = Float64Array.from({ length: b.length >> 1 }, (_, i) => b.readInt16LE(i * 2));
  const cut = highpass(highpass(x, 200, 0.5412), 200, 1.3066);
  console.log(`${basename(f, '.wav')}\n  as recorded: ${runs(x)}\n  bass cut:    ${runs(Int16Array.from(cut, (v) => Math.max(-32768, Math.min(32767, Math.round(v)))))}`);
}
