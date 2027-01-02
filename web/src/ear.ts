// The ears in the browser: the microphone, brought down to 16 kHz mono 16-bit, fed to the same detectors the phone
// runs (pump.ts and grind.ts, checked against the phone in pump.test.ts and grind.test.ts).
//
// What the web cannot do like the dock: the page must stay open and in front (a browser stops the mic in the
// background), it needs HTTPS and the visitor's permission, and a phone's own mic may roll off the 50/60 Hz hum
// more than the Mi A2 Lite's does (VERIFY on real phones). Echo cancellation, noise suppression and automatic gain
// are switched off: each of them would treat a steady hum as noise and remove it.
import { PumpDetector, RATE } from './pump';
import { closeMic, micAllowed, openMic, shell, type MicFeed } from './shell';
import { del, get, set } from './store';

/**
 * "yes" once the visitor has let Luxe listen in this browser. An iPhone forgets the permission after a minute without
 * listening (and answers "prompt" when asked), so without this note every step waited for another tap on "Enable
 * microphone", and a shot nobody tapped for was never heard.
 */
const MIC_YES = 'audio.mic';
/** An AudioContext the browser will not start without a tap may leave resume() open for good: wait this long. */
const RESUME_MS = 1500;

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

/** Anything that listens to 16 kHz samples; [overFloor] in dB drives the meter. */
export interface MicDetector { feed(buf: Int16Array, n?: number): void; overFloor: number }

export class Ear {
  state: EarState = 'off';
  private ctx: AudioContext | null = null;
  private stream: MediaStream | null = null;
  private node: AudioWorkletNode | null = null;
  /** The iPhone app's own microphone, in place of the three above. */
  private feed: MicFeed | null = null;
  private wake: { release(): Promise<void> } | null = null;
  private detector: MicDetector | null = null;
  private out = new Int16Array(1600);
  private outN = 0;
  private acc = 0;
  private accN = 0;
  private pos = 0;
  /** performance.now() of the first 16 kHz sample fed, so a sample position becomes a time on the page's clock. */
  private t0 = 0;
  /** Counts the listening sessions, so an answer that comes after stop() is dropped. */
  private turn = 0;

  /**
   * [make] builds the detector for one listening session; [at] turns its sample positions into performance.now()
   * times. [meterDb] is the level that fills the meter (40 for the pump and the beep, 30 for the grinder's treble).
   */
  constructor(private make: (at: (sample: number) => number) => MicDetector, private onState: (s: EarState) => void, private meterDb = 40) {}

  /** The pump's mains hum (the timer). */
  static pump(mainsHz: number, onPump: (on: boolean, at: number) => void, onState: (s: EarState) => void) {
    return new Ear((at) => new PumpDetector(mainsHz, (on, sample) => onPump(on, at(sample))), onState);
  }

  static supported() {
    if (shell) return true;
    return typeof navigator !== 'undefined' && !!navigator.mediaDevices?.getUserMedia && typeof AudioWorkletNode !== 'undefined';
  }

  /** Listen without a tap: the browser allows the mic for this site, or did before (then it asks again by itself). */
  static async granted(): Promise<boolean> {
    if (shell) return micAllowed();
    if (get(MIC_YES) === 'yes') return true;
    try {
      const p = await navigator.permissions?.query({ name: 'microphone' as PermissionName });
      return p?.state === 'granted';
    } catch { return false; }
  }

  /** Live meter, 0–1: the sound over the room's floor, as the phone's EarRow shows it. */
  level() { return Math.max(0, Math.min(1, (this.detector?.overFloor ?? 0) / this.meterDb)); }

  private set(s: EarState) { this.state = s; this.onState(s); }

  async start() {
    if (this.state === 'listening' || this.state === 'asking') return;
    if (!Ear.supported()) return this.set('unsupported');
    if (this.stream || this.feed) this.stop();
    this.set('asking');
    const turn = ++this.turn;
    if (shell) return this.startShell(turn);
    let stream: MediaStream;
    try {
      stream = await navigator.mediaDevices.getUserMedia({
        audio: { echoCancellation: false, noiseSuppression: false, autoGainControl: false, channelCount: 1 },
      });
    } catch {
      if (turn !== this.turn) return;
      del(MIC_YES);
      return this.set('blocked');
    }
    // The step was left while the browser was still asking: this microphone belongs to nobody.
    if (turn !== this.turn) { stream.getTracks().forEach((t) => t.stop()); return; }
    this.stream = stream;
    if (get(MIC_YES) !== 'yes') set(MIC_YES, 'yes');
    try {
      const ctx = new AudioContext();
      this.ctx = ctx;
      const url = URL.createObjectURL(new Blob([WORKLET], { type: 'text/javascript' }));
      await ctx.audioWorklet.addModule(url);
      URL.revokeObjectURL(url);
      if (turn !== this.turn) return;
      const src = ctx.createMediaStreamSource(stream);
      const node = new AudioWorkletNode(ctx, 'luxe-tap', { numberOfInputs: 1, numberOfOutputs: 0 });
      this.node = node;
      const step = RATE / ctx.sampleRate;
      this.detector = this.make((sample) => this.t0 + (sample / RATE) * 1000);
      this.t0 = 0;
      node.port.onmessage = (e: MessageEvent<Float32Array>) => {
        const x = e.data;
        if (!this.t0) this.t0 = performance.now() - (x.length / ctx.sampleRate) * 1000;
        // Box filter down to 16 kHz: average the input samples that fall on each output sample. Plenty for the
        // 50/60 Hz line; at the beep's 4 kHz a 48 kHz input loses under 1 dB, and the grinder's hiss is broadband.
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
      if (ctx.state !== 'running') await Promise.race([ctx.resume().catch(() => {}), new Promise((r) => setTimeout(r, RESUME_MS))]);
      if (turn !== this.turn) return;
      // Without a tap a browser may keep the sound suspended: offer the button again, a tap starts it.
      if ((ctx.state as string) !== 'running') return this.stop();
      this.set('listening');
      // A call, Siri or a look at another app takes the microphone away and the page hears silence: say so (the button is
      // back) and start afresh once it returns, because the lost seconds would put every later time off.
      const lost = () => { if (turn === this.turn && this.state === 'listening') this.set('off'); };
      const back = () => { if (turn === this.turn && this.state === 'off') void this.start(); };
      stream.getAudioTracks().forEach((t) => { t.onended = lost; t.onmute = lost; t.onunmute = back; });
      ctx.onstatechange = () => (ctx.state === 'running' ? back() : lost());
      const wake = await (navigator as any).wakeLock?.request('screen').catch(() => null) ?? null;
      if (turn === this.turn) this.wake = wake; else wake?.release().catch(() => {});
    } catch {
      if (turn !== this.turn) return;
      this.stop();
      this.set('unsupported');
    }
  }

  /** In the iPhone app: 16 kHz samples arrive as they are, each with its age, so the clock needs no guess. */
  private async startShell(turn: number) {
    const ours = () => turn === this.turn;
    this.t0 = 0;
    this.detector = this.make((sample) => this.t0 + (sample / RATE) * 1000);
    const feed: MicFeed = this.feed = {
      samples: (x, agoMs) => {
        if (!ours()) return;
        if (!this.t0) this.t0 = performance.now() - agoMs - (x.length / RATE) * 1000;
        this.detector!.feed(x, x.length);
      },
      lost: () => { if (ours() && this.state === 'listening') this.set('off'); },
      back: () => { if (ours() && this.state === 'off') void this.start(); },
    };
    const r = await openMic(feed);
    if (!ours()) return;
    if (r === 'ok') return this.set('listening');
    this.stop();
    this.set(r);
  }

  stop() {
    this.turn++;
    if (this.feed) closeMic(this.feed);
    this.feed = null;
    if (this.ctx) this.ctx.onstatechange = null;
    this.stream?.getTracks().forEach((t) => { t.onended = null; t.onmute = null; t.onunmute = null; });
    this.node?.port.close();
    this.node?.disconnect();
    this.stream?.getTracks().forEach((t) => t.stop());
    this.ctx?.close().catch(() => {});
    this.wake?.release().catch(() => {});
    this.node = null; this.stream = null; this.ctx = null; this.wake = null; this.detector = null;
    this.outN = 0; this.acc = 0; this.accN = 0; this.pos = 0;
    if (this.state === 'listening' || this.state === 'asking') this.set('off');
  }
}
