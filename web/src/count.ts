// How many people use the web app, without knowing who: this browser works out by itself whether it is new or back and
// sends that one word, at most once a day, plus one more on a day with a shot. No id, no cookie, nothing about the coffee.
// The relay (relay/src/tally.ts) adds one to that day's total and keeps nothing else. Off in Settings, or with the
// browser's Do Not Track / Global Privacy Control. Only on the real site: never in a copy, a test or a host's guest menu.
import { get, sandboxed, today } from './store';
import { relayUrl } from './linked';

export const COUNT = 'count.on'; // "off" = never send
const FIRST = 'count.first', OPEN = 'count.open', SHOT = 'count.shot'; // local days: first seen, last sent
const SITE = 'davidmarinangeli.github.io';

/** new: first day here; back: in the first week after it; week: 7–29 days after; month: later; known: used Luxe before counting began. */
export type Who = 'new' | 'back' | 'week' | 'month' | 'known';
export function who(first: number | null, day: number, usedBefore: boolean): Who {
  if (first == null) return usedBefore ? 'known' : 'new';
  if (first < 0) return 'known';
  const n = day - first;
  return n <= 0 ? 'new' : n < 7 ? 'back' : n < 30 ? 'week' : 'month';
}

export type From = 'reddit' | 'linkedin' | 'google' | 'github' | 'other' | 'direct';
const SOURCES: [From, RegExp][] = [
  ['reddit', /(^|\.)(reddit\.com|redd\.it)$/], ['linkedin', /(^|\.)(linkedin\.com|lnkd\.in)$/],
  ['google', /(^|\.)google\.[a-z.]+$/], ['github', /(^|\.)github\.com$/],
];
/** The short tags for links in a post: …/Luxe/?l reads better there than ?from=linkedin, and says the same. */
const SHORT: [string, From][] = [['l', 'linkedin'], ['r', 'reddit']];
/** Which kind of place a new visitor came from: a link with ?from=reddit (or ?r) says so (apps often hide it), else the page before this one. */
export function from(search: string, referrer: string): From {
  const query = new URLSearchParams(search);
  const short = SHORT.find(([k]) => query.has(k));
  if (short) return short[1];
  const tag = query.get('from');
  const named = SOURCES.find(([n]) => n === tag);
  if (named) return named[0];
  // Android apps give their package name: android-app://com.linkedin.android/
  const app = /^android-app:\/\/com\.(reddit|linkedin|google)\b/.exec(referrer);
  if (app) return app[1] as From;
  let host = '';
  try { host = new URL(referrer).hostname; } catch { return 'direct'; }
  if (host === SITE) return 'direct';
  return SOURCES.find(([, re]) => re.test(host))?.[0] ?? 'other';
}

const day = (k: string) => { const v = localStorage.getItem(k); return v == null ? null : Number(v); };
const mayCount = () => {
  const n = navigator as Navigator & { globalPrivacyControl?: boolean };
  return location.hostname === SITE && !sandboxed() && get(COUNT) !== 'off' && !n.globalPrivacyControl && n.doNotTrack !== '1' && !!relayUrl();
};
/** Plain text and no headers: one request, no preflight. A miss is a miss: the app never waits for it or retries in a loop. */
async function send(body: object): Promise<boolean> {
  try {
    return (await fetch(`${relayUrl()}/v1/count`, { method: 'POST', body: JSON.stringify(body), keepalive: true, credentials: 'omit', referrerPolicy: 'no-referrer' })).ok;
  } catch { return false; }
}

let busy = false;
async function opened(source: From) {
  const now = today();
  if (busy || !mayCount() || day(OPEN) === now) return;
  busy = true;
  const w = who(day(FIRST), now, ['machine.model', 'shots', 'beans'].some((k) => localStorage.getItem(k) != null));
  if (day(FIRST) == null) localStorage.setItem(FIRST, String(w === 'known' ? -1 : now)); // even after a miss: tomorrow it is no longer new
  if (await send(w === 'new' ? { open: w, from: source } : { open: w })) localStorage.setItem(OPEN, String(now));
  busy = false;
}

/** A shot was made with the guide: counted once a day, however many there are. */
export async function countShot() {
  const now = today();
  if (!mayCount() || day(SHOT) === now) return;
  localStorage.setItem(SHOT, String(now));
  if (!(await send({ shot: 1 }))) localStorage.removeItem(SHOT);
}

/** Before the app draws: it clears the tag from the address. A phone that keeps Luxe open counts again on the next day. */
export function startCount() {
  const source = from(location.search, document.referrer);
  void opened(source);
  document.addEventListener('visibilitychange', () => { if (document.visibilityState === 'visible') void opened(source); });
}
