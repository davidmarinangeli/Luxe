// The pump ear in the browser: the microphone, brought down to 16 kHz mono 16-bit, fed to the same PumpDetector the
// phone runs (pump.ts, checked against the phone in pump.test.ts).
//
// What the web cannot do like the dock: the page must stay open and in front (a browser stops the mic in the
// background), it needs HTTPS and the visitor's permission, and a phone's own mic may roll off the 50/60 Hz hum
// more than the Mi A2 Lite's does (VERIFY on real phones). Echo cancellation, noise suppression and automatic gain
// are switched off: each of them would treat a steady hum as noise and remove it.
import { PumpDetector, RATE } from './pump';

/** Copies the mic's first channel out in blocks of 2048 samples (16 render quanta). */
const WORKLET = `
class Tap extends AudioWorkletProcessor {
  constructor() { super(); this.buf = new Float32Array(2048); this.n = 0; }
  process(inputs) {
    const ch = inputs[0] && inputs[0][0];
    if (ch) for (let i = 0; i < ch.length; i++) {
      this.buf[this.n++] = ch[i];
      if (this.n === this.buf.length) { this.port.postMessage(this.buf.slice(0)); this.n = 0; }
    }
    return true;
  }
}
registerProcessor('luxe-tap', Tap);
`;

export type EarState = 'off' | 'asking' | 'listening' | 'blocked' | 'unsupported';

export class Ear {
  state: EarState = 'off';
  /** The pump is running now. */
  on = false;
  private ctx: AudioContext | null = null;
  private stream: MediaStream | null = null;
  private node: AudioWorkletNode | null = null;
  private wake: { release(): Promise<void> } | null = null;
  private detector: PumpDetector | null = null;
  private out = new Int16Array(1600);
  private outN = 0;
  private acc = 0;
  private accN = 0;
  private pos = 0;
  /** performance.now() of the first 16 kHz sample fed, so a sample position becomes a time on the page's clock. */
  private t0 = 0;

  constructor(private mainsHz: number, private onPump: (on: boolean, at: number) => void, private onState: (s: EarState) => void) {}

  static supported() {
    return typeof navigator !== 'undefined' && !!navigator.mediaDevices?.getUserMedia && typeof AudioWorkletNode !== 'undefined';
  }

  /** The browser already allows the mic for this site: the timer can listen without a tap. */
  static async granted(): Promise<boolean> {
    try {
      const p = await navigator.permissions?.query({ name: 'microphone' as PermissionName });
      return p?.state === 'granted';
    } catch { return false; }
  }

  /** Live meter, 0–1: the hum over the room's floor, as the phone's EarRow shows it. */
  level() { return Math.max(0, Math.min(1, (this.detector?.overFloor ?? 0) / 40)); }

  private set(s: EarState) { this.state = s; this.onState(s); }

  async start() {
    if (this.state === 'listening' || this.state === 'asking') return;
    if (!Ear.supported()) return this.set('unsupported');
    this.set('asking');
    try {
      this.stream = await navigator.mediaDevices.getUserMedia({
        audio: { echoCancellation: false, noiseSuppression: false, autoGainControl: false, channelCount: 1 },
      });
    } catch {
      return this.set('blocked');
    }
    try {
      const ctx = new AudioContext();
      this.ctx = ctx;
      const url = URL.createObjectURL(new Blob([WORKLET], { type: 'text/javascript' }));
      await ctx.audioWorklet.addModule(url);
      URL.revokeObjectURL(url);
      const src = ctx.createMediaStreamSource(this.stream);
      const node = new AudioWorkletNode(ctx, 'luxe-tap', { numberOfInputs: 1, numberOfOutputs: 0 });
      this.node = node;
      const step = RATE / ctx.sampleRate;
      this.detector = new PumpDetector(this.mainsHz, (on, sample) => {
        this.on = on;
        this.onPump(on, this.t0 + (sample / RATE) * 1000);
      });
      this.t0 = 0;
      node.port.onmessage = (e: MessageEvent<Float32Array>) => {
        const x = e.data;
        if (!this.t0) this.t0 = performance.now() - (x.length / ctx.sampleRate) * 1000;
        // Box filter down to 16 kHz: average the input samples that fall on each output sample. Plenty for a
        // 50/60 Hz line; the detector only looks below 100 Hz.
        for (let i = 0; i < x.length; i++) {
          this.acc += x[i]; this.accN++;
          this.pos += step;
          if (this.pos >= 1) {
            this.pos -= 1;
            const v = Math.max(-1, Math.min(1, this.acc / this.accN));
            this.out[this.outN++] = Math.round(v * 32767);
            this.acc = 0; this.accN = 0;
            if (this.outN === this.out.length) { this.detector!.feed(this.out, this.outN); this.outN = 0; }
          }
        }
      };
      src.connect(node);
      if (ctx.state === 'suspended') await ctx.resume().catch(() => {});
      // Safari and Chrome start an AudioContext suspended until the page has had a tap: ask for one then.
      if (ctx.state !== 'running') { this.stop(); return this.set('blocked'); }
      this.wake = await (navigator as any).wakeLock?.request('screen').catch(() => null) ?? null;
      this.set('listening');
    } catch {
      this.stop();
      this.set('unsupported');
    }
  }

  stop() {
    this.node?.port.close();
    this.node?.disconnect();
    this.stream?.getTracks().forEach((t) => t.stop());
    this.ctx?.close().catch(() => {});
    this.wake?.release().catch(() => {});
    this.node = null; this.stream = null; this.ctx = null; this.wake = null; this.detector = null;
    this.on = false;
    this.outN = 0; this.acc = 0; this.accN = 0; this.pos = 0;
    if (this.state === 'listening' || this.state === 'asking') this.set('off');
  }
}
