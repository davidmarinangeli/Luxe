// The app's sounds (Chimes.kt on the phone): one per moment, made by tools/sounds/. The web has no scale, so five.
// A browser plays nothing before the first tap, so the context is opened (and the sounds loaded) on that tap.
import dial from './sounds/dial.mp3?url';
import step from './sounds/step.mp3?url';
import shotStart from './sounds/shot_start.mp3?url';
import shotEnd from './sounds/shot_end.mp3?url';
import ready from './sounds/ready.mp3?url';
import { playFile, shell } from './shell';
import { get } from './store';

const FILES = { dial, step, shotStart, shotEnd, ready };
export type Chime = keyof typeof FILES;
export const SOUNDS = 'sound.on'; // "on" | "off", as on the phone

let ctx: AudioContext | null = null;
const buffers: Partial<Record<Chime, AudioBuffer>> = {};

function unlock() {
  if (shell) return; // the iPhone app plays them itself: see chime
  if (typeof AudioContext === 'undefined') return;
  if (!ctx) {
    const c = ctx = new AudioContext();
    for (const k of Object.keys(FILES) as Chime[]) {
      void fetch(FILES[k]).then((r) => r.arrayBuffer()).then((b) => c.decodeAudioData(b)).then((b) => { buffers[k] = b; })
        .catch(() => { /* offline before the first load: that sound stays silent */ });
    }
  }
  // Safari suspends it when the app goes to the background.
  if (ctx.state !== 'running') void ctx.resume().catch(() => {});
}

/** Opens the sound on the first tap, and again after the browser has paused it. */
export function listenForFirstTap() {
  addEventListener('pointerup', unlock, true);
  addEventListener('keydown', unlock, true);
}

/** Plays a moment's sound; [force] plays it whatever the setting (Settings lets it be heard when switched on). */
export function chime(k: Chime, force = false) {
  if (shell) { if (force || get(SOUNDS) !== 'off') playFile(FILES[k]); return; }
  const b = buffers[k];
  if (!ctx || ctx.state !== 'running' || !b || (!force && get(SOUNDS) === 'off')) return;
  const s = ctx.createBufferSource();
  s.buffer = b;
  s.connect(ctx.destination);
  s.start();
}
