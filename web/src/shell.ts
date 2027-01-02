// The iPhone app (ios/): this same web app in a small Swift shell. Here is everything the page asks of it; the other side
// is WebController.swift. In a browser `shell` is false and nothing in this file does anything.
//
// What the shell adds: the microphone in iOS's measurement mode (Safari may cut the bass the pump hums in, and forgets its
// permission after a minute), sounds that never fight that microphone for the audio session, and the browser parts a web
// view lacks (saving a file, printing, sharing, vibrating, keeping the screen on, YouTube's player).
interface Port { postMessage(m: object): Promise<unknown> }
const port = (globalThis as any).webkit?.messageHandlers?.luxe as Port | undefined;
export const shell = port != null;
/**
 * What the App Store version leaves out. Gemini: its terms allow only paid use in apps offered in the EU, the UK and Switzerland,
 * and a key typed by the user is free by default; Apple wants a yes before anything goes to an AI company. Ninja's product photos:
 * Apple asks for permission for other people's pictures (5.2.1), and there is none. The coach, the barcode and the painted steps do without.
 */
export const withGemini = !shell;
export const ninjaPhotos = !shell;
const ask = <T,>(what: string, rest: object = {}) => (port ? port.postMessage({ do: what, ...rest }) as Promise<T> : Promise.reject(new Error('no shell')));
const tell = (what: string, rest: object = {}) => void ask(what, rest).catch(() => {});

// ----- the microphone -----
/** [samples]: 16 kHz mono; [agoMs]: how long ago its last one was heard. [lost]: a call or another app has the microphone; [back]: it is free again. */
export interface MicFeed { samples(x: Int16Array, agoMs: number): void; lost(): void; back(): void }
const feeds = new Set<MicFeed>();

export const micAllowed = () => ask<boolean>('micAllowed').catch(() => false);
export async function openMic(feed: MicFeed): Promise<'ok' | 'blocked' | 'unsupported'> {
  feeds.add(feed);
  const r = await ask<string>('mic', { on: true }).catch(() => 'unsupported');
  if (r === 'ok') return 'ok';
  feeds.delete(feed);
  return r === 'blocked' ? 'blocked' : 'unsupported';
}
export function closeMic(feed: MicFeed) {
  if (feeds.delete(feed) && !feeds.size) tell('mic', { on: false });
}
/** Little-endian 16-bit samples, as base64. */
export function pcm(b64: string): Int16Array {
  const s = atob(b64), bytes = new Uint8Array(s.length & ~1);
  for (let i = 0; i < bytes.length; i++) bytes[i] = s.charCodeAt(i);
  return new Int16Array(bytes.buffer);
}

// ----- the rest -----
export const playFile = (url: string) => tell('sound', { url });
export const saveFile = (name: string, text: string) => tell('save', { name, text });
/** auto | light | dark: the status bar and the system's own sheets follow the app. */
export const followTheme = (mode: string) => tell('theme', { mode });
/** YouTube's player refuses a page without a web address, which this one is: the shell opens it in a page of its own. */
export const playClip = (clip: { video: string; from: number; to: number }, close: string, note: string) => tell('clip', { ...clip, close, note });

/** What a browser has and a web view does not, under the browser's own names. Call before the app renders. */
export function installShell() {
  if (!shell) return;
  (globalThis as any).luxeShell = {
    mic: (b64: string, agoMs: number) => { const x = pcm(b64); [...feeds].forEach((f) => f.samples(x, agoMs)); },
    micLost: () => [...feeds].forEach((f) => f.lost()),
    micBack: () => [...feeds].forEach((f) => f.back()),
  };
  let awake = 0;
  const give = (name: string, value: unknown) => Object.defineProperty(navigator, name, { value, configurable: true });
  give('wakeLock', {
    async request() {
      if (++awake === 1) tell('awake', { on: true });
      let held = true;
      return { async release() { if (held && ((held = false), --awake === 0)) tell('awake', { on: false }); } };
    },
  });
  give('vibrate', () => { tell('haptic'); return true; });
  give('share', async (d: { title?: string; text?: string; url?: string }) => { await ask('share', { text: d.url ?? d.text ?? '' }); });
  give('clipboard', { writeText: (text: string) => ask('copy', { text }) });
  window.print = () => tell('print');
}
