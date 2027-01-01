// The web's pump ear against the phone's: the same synthetic audio (same generator as WebParityExport.synth)
// must switch on and off at the same samples as PumpDetector.kt did.
import { describe, expect, it } from 'vitest';
import parity from './gen/parity.json';
import { PumpDetector, RATE, coldQuietMs, pumpRun, runStart } from './pump';

type Spec = { name: string; hz: number; seconds: number; noise: number; voice?: number; noBass?: boolean; seed: number; bursts: number[][]; expect: { on: boolean; sample: number }[] };

function synth(s: Spec): Int16Array {
  const n = Math.trunc(s.seconds * RATE);
  const out = new Int16Array(n);
  let seed = BigInt(s.seed);
  const voice = s.voice ?? 0;
  for (let i = 0; i < n; i++) {
    seed = (seed * 1103515245n + 12345n) & 0x7fffffffn;
    const r = (Number(seed) / 0x7fffffff) * 2 - 1;
    const t = i / RATE;
    let v = r * s.noise + voice * Math.sin(2 * Math.PI * 220 * t) * (0.5 + 0.5 * Math.sin(2 * Math.PI * 3 * t));
    for (const [a, b, amp] of s.bursts) if (t >= a && t < b) v += amp * (s.noBass
      ? [4, 5, 6, 7, 8, 9, 10, 11, 12].reduce((a, k) => a + Math.sin(2 * Math.PI * k * s.hz * t), 0)
      : Math.sin(2 * Math.PI * s.hz * t) + 0.3 * Math.sin(2 * Math.PI * 2 * s.hz * t));
    out[i] = Math.round(Math.max(-32768, Math.min(32767, v)));
  }
  return out;
}

describe('pump ear parity with the phone', () => {
  for (const s of (parity as unknown as { pump: Spec[] }).pump) {
    it(s.name, () => {
      const audio = synth(s);
      const got: { on: boolean; sample: number }[] = [];
      const det = new PumpDetector(s.hz, (on, sample) => got.push({ on, sample }));
      for (let i = 0; i < audio.length; i += 1600) det.feed(audio.subarray(i, Math.min(audio.length, i + 1600)));
      expect(got).toEqual(s.expect);
    });
  }
  it('hears a pump without its bass, and no voice', () => {
    const ons = (name: string) => (parity as unknown as { pump: Spec[] }).pump.find((s) => s.name === name)!.expect.map((e) => Math.round(e.sample / 1600) / 10);
    for (const [name, want] of [['no_bass_50', [2, 3.3, 12.3, 27]], ['no_bass_60', [2, 3.3, 12.3, 22]], ['voice_only', []]] as const) {
      expect(ons(name).length).toBe(want.length);
      ons(name).forEach((t, i) => expect(Math.abs(t - want[i])).toBeLessThan(0.4));
    }
  });
});

describe('what a run is as it begins, as runStart() on the phone', () => {
  it('the main run is the last one after a soak, not the first after any noise', () => {
    expect(runStart(0, 0, false, true)).toBe('same');
    expect(runStart(9000, 1, false, true)).toBe('main');
    expect(runStart(21500, 1, false, true)).toBe('main');
    expect(runStart(9000, 2, true, true)).toBe('main');
    expect(runStart(500, 2, true, true)).toBe('same');
  });
  it('a noise long before is not this shot, unless Start was tapped', () => {
    expect(runStart(51000, 2, true, true)).toBe('again');
    expect(runStart(51000, 2, true, false)).toBe('main');
  });
  it('cold-pressed: the second burst stays the main one', () => {
    expect(runStart(14600, 1, false, true, true)).toBe('main');
    expect(runStart(45000, 2, true, true, true)).toBe('same');
  });
});

describe('pump runs, as pumpRun() on the phone', () => {
  it('espresso: pulse then main, a missed pulse still ends', () => {
    expect(pumpRun(1300, 0, false, false)).toBe('pulse');
    expect(pumpRun(20000, 1, false, false)).toBe('main');
    expect(pumpRun(20000, 0, false, false)).toBe('main');
  });
  it('americano: the water first does not end the shot', () => {
    expect(pumpRun(40000, 0, true, false)).toBe('water');
    expect(pumpRun(1300, 0, true, true)).toBe('pulse');
    expect(pumpRun(20000, 1, true, true)).toBe('main');
    expect(pumpRun(20000, 0, true, true)).toBe('main');
    expect(pumpRun(20000, 1, true, false)).toBe('main');
  });
  it('cold-pressed: no burst ends the shot, however long', () => {
    expect(pumpRun(1300, 0, false, false, true)).toBe('burst');
    expect(pumpRun(5300, 0, false, false, true)).toBe('burst');
    expect(pumpRun(20000, 3, false, false, true)).toBe('burst');
  });
  it('cold-pressed: silence ends the shot only past three minutes, or half a minute after a later burst', () => {
    expect(coldQuietMs(5_400)).toBe(174_600);
    expect(coldQuietMs(24_000)).toBe(156_000);
    expect(coldQuietMs(170_000)).toBe(30_000);
  });
});
