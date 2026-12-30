// Port of app/src/main/java/com/luxe/companion/audio/PumpDetector.kt: same maths, same thresholds, same sample
// positions (web/src/pump.test.ts checks it against the phone's answers in gen/parity.json).
//
// Hears the machine's pump. The pump hums at the AC mains frequency (50 Hz in EU/UK, 60 Hz in US/CA), about 40 dB
// above a quiet kitchen and clear of a podcast. Every 100 ms it looks at the last 200 ms: power at the mains
// frequency against its neighbours (± 15 Hz) and against the room's own hum floor. Three frames in a row switch it on
// or off; events carry the sample where the change began. Samples are 16 kHz mono, 16-bit values.
export const RATE = 16_000;
const SIDE_OFFSET_HZ = 15;
const HOP = RATE / 10;
const WIN = HOP * 2;
const FRAMES = 3;
const RISE_DB = 18;
const TONE_DB = 10;

export class PumpDetector {
  private window = new Int16Array(WIN);
  private head = 0;
  private filled = 0;
  private sinceHop = 0;
  private total = 0;
  private hann = Float64Array.from({ length: WIN }, (_, i) => 0.5 - 0.5 * Math.cos((2 * Math.PI * i) / (WIN - 1)));
  private history: number[] = [];
  private floor = 0;
  private streak = 0;
  on = false;
  /** dB of the hum over the room's floor in the last frame, for a live meter. */
  overFloor = 0;

  constructor(private mainsHz: number, private onChange: (on: boolean, sample: number) => void) {}

  feed(buf: ArrayLike<number>, n = buf.length) {
    for (let i = 0; i < n; i++) {
      this.window[this.head] = buf[i];
      this.head = (this.head + 1) % WIN;
      if (this.filled < WIN) this.filled++;
      this.total++;
      if (this.filled === WIN && ++this.sinceHop >= HOP) { this.sinceHop = 0; this.frame(); }
    }
  }

  private frame() {
    const p = db(this.goertzel(this.mainsHz));
    const side = db((this.goertzel(this.mainsHz - SIDE_OFFSET_HZ) + this.goertzel(this.mainsHz + SIDE_OFFSET_HZ)) / 2);
    if (!this.on) {
      this.history.push(p);
      if (this.history.length > 100) this.history.shift();
      this.floor = [...this.history].sort((a, b) => a - b)[Math.floor(this.history.length / 10)];
    }
    this.overFloor = p - this.floor;
    const loud = p > this.floor + RISE_DB && p - side > TONE_DB;
    this.streak = loud !== this.on ? this.streak + 1 : 0;
    if (this.streak >= FRAMES) {
      this.on = loud;
      this.streak = 0;
      // The change began about FRAMES hops before now, plus half a window.
      this.onChange(this.on, Math.max(0, this.total - FRAMES * HOP - WIN / 2));
    }
  }

  private goertzel(f: number) {
    const k = 2 * Math.cos((2 * Math.PI * f) / RATE);
    let s1 = 0, s2 = 0;
    for (let i = 0; i < WIN; i++) {
      const s0 = this.window[(this.head + i) % WIN] * this.hann[i] + k * s1 - s2;
      s2 = s1; s1 = s0;
    }
    return s1 * s1 + s2 * s2 - k * s1 * s2;
  }
}

const db = (v: number) => 10 * Math.log10(v + 1);

/** A pump run at least this long is the main extraction, shorter ones are the pre-infusion pulse (MAIN_MIN_MS). */
export const MAIN_MIN_MS = 5000;

/**
 * Cold-pressed coffee is pumped in bursts, and the machine takes about 2 min 20 s over it. On a recorded one (issue #46)
 * the pump ran 5.4 s, paused 14.6 s, ran 4 s and was then silent for at least 39 s, so no short silence can mean the end:
 * the shot is never ended by silence before COLD_BREW_MS, and after that only by this much of it. As on the phone.
 */
export const COLD_QUIET_MS = 30_000;
/** Longer than a cold-pressed brew takes on the machine (~142 s on issue #46, 2.5 min in a review). */
export const COLD_BREW_MS = 180_000;

/** How long the pump must stay silent after a cold-pressed burst that stopped [sinceStart] ms into the shot. */
export const coldQuietMs = (sinceStart: number) => Math.max(COLD_QUIET_MS, COLD_BREW_MS - sinceStart);

export type PumpRun = 'pulse' | 'water' | 'main' | 'burst';

/**
 * Names a finished pump run, as pumpRun() in LuxeViewModel.kt. Short runs are the pre-infusion pulse. An americano
 * pours its hot water with the same pump, so a long run before any pulse is the water, once; the long run after the
 * pulse is the espresso and ends the shot. A cold-pressed run never ends the shot by its length (issue #46: the first,
 * 5.3 s long, did): it is a burst, and a long silence ends the shot (coldQuietMs).
 */
export function pumpRun(ms: number, pulses: number, americano: boolean, waterDone: boolean, coldPressed = false): PumpRun {
  if (coldPressed) return 'burst';
  if (ms < MAIN_MIN_MS) return 'pulse';
  if (americano && pulses === 0 && !waterDone) return 'water';
  return 'main';
}
