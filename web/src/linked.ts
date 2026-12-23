// This phone linked to a dock (LinkSync.kt there): drinks and inventory kept the same on both through the relay, which
// only ever sees encrypted rows (docs/linked-phones.md). Everything it needs lives in this browser's storage.
import { M } from './machine';
import { get, ping, sandboxed, set, subscribe } from './store';
import { newId } from './mine';
import { join as merge, scan, shared, take, type Items, type Row, type Values } from './linkmerge';
import { b64, cleanCode, open, phoneSide, random, readInvite, roomKeys, rowId, seal, stretch, unb64, type Invite, type RoomKeys } from './linkcrypto';

/** {r: room, k: its secret, d: this device, s: its password, c: last row number seen}. Never leaves this browser. */
export const LINK_STATE = 'link.state';
export const LINK_ITEMS = 'link.items';
export const LINK_FRESH = 'link.fresh'; // {drinkId: "from whom"}: arrived from another device, not opened here
export const SIGNATURE = 'link.sign';
export const PHONE_NAME = 'link.phone';
interface State { r: string; k: string; d: string; s: string; c: number }

const EVERY_MS = 20_000;
const json = <T,>(k: string, or: T): T => { try { return JSON.parse(localStorage.getItem(k) ?? '') as T; } catch { return or; } };
const state = () => json<State | null>(LINK_STATE, null);
export const relayUrl = (): string => import.meta.env.VITE_RELAY ?? M.relayUrl ?? '';
export const isLinked = () => get(LINK_STATE) != null;

export const fresh = (): Record<string, string> => { try { return JSON.parse(get(LINK_FRESH) ?? '{}'); } catch { return {}; } };
export const hasFresh = () => Object.keys(fresh()).length > 0;
/** Opened here: its dot goes. */
export function seen(id: string) {
  const f = fresh();
  if (!(id in f)) return;
  delete f[id];
  set(LINK_FRESH, JSON.stringify(f));
}
export const pairInHash = (hash: string) => /^#pair=([A-Za-z0-9_-]+)/.exec(hash)?.[1] ?? null;
export const setSignature = (n: string) => set(SIGNATURE, n.trim());

/** Did the last exchange get through? null until the first one. */
let lastOk: boolean | null = null;
export const inTouch = () => lastOk !== false;

export type LinkError = 'code' | 'net' | 'full' | 'quiet';
export class LinkFailed extends Error { constructor(public why: LinkError) { super(why); } }
class Status extends Error { constructor(public status: number, public error: string) { super(error); } }

async function post<T>(path: string, body: unknown = {}, auth?: string): Promise<T> {
  let r: Response;
  try {
    r = await fetch(`${relayUrl()}/v1/${path}`, {
      method: 'POST', body: JSON.stringify(body), signal: AbortSignal.timeout(15_000), headers: auth ? { Authorization: `Bearer ${auth}` } : {},
    });
  } catch { throw new LinkFailed('net'); }
  const b = await r.json().catch(() => ({}));
  if (!r.ok) throw new Status(r.status, String(b?.error ?? ''));
  return b as T;
}

// ----- reading and writing what is shared -----
function values(): Values {
  const out: Values = {};
  for (let i = 0; i < localStorage.length; i++) { const k = localStorage.key(i)!; if (shared(k)) out[k] = localStorage.getItem(k)!; }
  return out;
}
const put = (k: string, v: string | null) => { if (v == null) localStorage.removeItem(k); else localStorage.setItem(k, v); };
const saveItems = (i: Items) => localStorage.setItem(LINK_ITEMS, JSON.stringify(i));

interface Wire { id: string; rev: number; blob: string }
interface Device { id: string; name: string; owner: boolean }
interface Answer { rev: number; done: { id: string; rev: number }[]; items: Wire[]; devices: Device[] }

/** Rows this app cannot read (a newer version's, or damaged) are left alone. */
async function read(keys: RoomKeys, wire: Wire[]): Promise<Row[]> {
  const out: Row[] = [];
  for (const w of wire) {
    try {
      const o = JSON.parse(await open(keys.text, w.id, w.blob));
      if (typeof o.k === 'string' && shared(o.k) && (o.v === null || typeof o.v === 'string') && Number.isFinite(o.t) && typeof o.by === 'string'
        && await rowId(keys, o.k) === w.id) out.push({ k: o.k, v: o.v, t: o.t, by: o.by, rev: w.rev });
    } catch { /* not ours to touch */ }
  }
  return out;
}
const nameLabel = (device: string) => `name:${device}`;
async function names(keys: RoomKeys, devices: Device[]) {
  const out: Record<string, string> = {};
  for (const d of devices) try { out[d.id] = d.owner ? '' : await open(keys.text, nameLabel(d.id), d.name); } catch { /* unnamed */ }
  return out;
}

async function exchange(): Promise<void> {
  for (let round = 0; round < 40; round++) {
    const s = state();
    if (!s || sandboxed()) return;
    const keys = await roomKeys(unb64(s.k));
    let items = json<Items>(LINK_ITEMS, {});
    if (scan(values(), items, s.d, Date.now())) saveItems(items);
    const pending = Object.entries(items).filter(([, i]) => i.p).slice(0, 50);
    const sent = new Map<string, { k: string; t: number }>();
    const push = [];
    for (const [k, i] of pending) {
      const id = await rowId(keys, k);
      sent.set(id, { k, t: i.t });
      push.push({ id, base: i.rev, blob: await seal(keys.text, id, JSON.stringify({ k, v: i.v, t: i.t, by: i.by })) });
    }
    const a = await post<Answer>(`room/${s.r}/sync`, { since: s.c, push }, `${s.d}.${s.s}`);
    const rows = await read(keys, a.items);
    const who = await names(keys, a.devices);
    // From here on nothing waits: what was edited meanwhile is noted first, then the rows are taken.
    if (state()?.d !== s.d) return;
    items = json<Items>(LINK_ITEMS, {});
    scan(values(), items, s.d, Date.now());
    for (const d of a.done) {
      const was = sent.get(d.id), i = was && items[was.k];
      if (!i) continue;
      i.rev = d.rev;
      if (i.t === was.t) delete i.p;
    }
    const f = fresh();
    let changed = false;
    for (const r of rows) {
      const had = items[r.k]?.v != null;
      if (!take(items, r)) continue;
      put(r.k, r.v);
      changed = true;
      if (!r.k.startsWith('mydrink.')) continue;
      const id = r.k.slice('mydrink.'.length);
      if (r.v == null) delete f[id];
      else if (!had && r.by !== s.d) f[id] = who[r.by] ?? '';
    }
    saveItems(items);
    localStorage.setItem(LINK_STATE, JSON.stringify({ ...s, c: a.rev }));
    if (changed) { localStorage.setItem(LINK_FRESH, JSON.stringify(f)); ping(); }
    if (!Object.values(items).some((i) => i.p)) return;
  }
}

/** One exchange at a time, across this browser's tabs too. */
const locked = <T,>(f: () => Promise<T>): Promise<T> =>
  (navigator.locks ? navigator.locks.request('luxe-link', f) as Promise<T> : (chain = chain.then(f, f)) as Promise<T>);
let chain: Promise<unknown> = Promise.resolve();

export async function syncNow() {
  if (!isLinked() || sandboxed() || !relayUrl()) return;
  const before = lastOk;
  try { await locked(exchange); lastOk = true; } catch (e) {
    if (e instanceof Status && e.status === 410) { forget(); return; } // the dock unlinked this phone: its drinks stay
    lastOk = false;
  }
  if (before !== lastOk) ping();
}
function forget() {
  localStorage.removeItem(LINK_STATE);
  localStorage.removeItem(LINK_ITEMS);
  lastOk = null;
  ping();
}

/** Keeps in step while the app is on screen: at once after a change here, every 20 s for the others'. */
export function startLink() {
  let soon: ReturnType<typeof setTimeout> | undefined;
  subscribe(() => {
    if (!isLinked() || sandboxed() || soon) return;
    soon = setTimeout(() => {
      soon = undefined;
      const s = state();
      if (s && scan(values(), json<Items>(LINK_ITEMS, {}), s.d, Date.now())) void syncNow();
    }, 400);
  });
  const look = () => { if (document.visibilityState === 'visible') void syncNow(); };
  document.addEventListener('visibilitychange', look);
  addEventListener('online', look);
  setInterval(look, EVERY_MS);
  look();
}

// ----- linking and unlinking -----
const wait = (ms: number) => new Promise((r) => setTimeout(r, ms));

/** The typed code's side of the exchange: the dock answers with the same thing its QR carries. */
async function inviteFor(code: string): Promise<Invite> {
  const { key, slot } = await stretch(code);
  try {
    const { pub } = await post<{ pub: string }>(`pair/${slot}/look`);
    const me = await phoneSide(key, pub);
    await post(`pair/${slot}/claim`, { pub: me.pub, proof: me.proof });
    for (let i = 0; i < 25; i++) {
      await wait(1200);
      const { box } = await post<{ box: string | null }>(`pair/${slot}/box`);
      if (!box) continue;
      const got = readInvite(await open(me.box, 'invite', box));
      if (got) return got;
      throw new LinkFailed('code');
    }
  } catch (e) {
    throw e instanceof LinkFailed ? e : new LinkFailed('code');
  }
  throw new LinkFailed('quiet');
}

/** A link that got the dock's answer but lost the network after it: tried again as the same phone, the invite is spent. */
let attempt: { code: string; inv: Invite; d: string; s: string } | null = null;

/** Links this phone with what the dock's QR carries, or with the code typed from it. */
export async function link(code: string, name: string): Promise<void> {
  if (attempt?.code !== code) {
    const inv = readInvite(code) ?? (cleanCode(code).length === 8 ? await inviteFor(cleanCode(code)) : null);
    if (!inv) throw new LinkFailed('code');
    attempt = { code, inv, d: b64(random(16)), s: b64(random(16)) };
  }
  const { inv, d, s: secret } = attempt;
  const keys = await roomKeys(inv.secret);
  const old = state();
  const s: State = { r: inv.room, k: b64(inv.secret), d, s: secret, c: 0 };
  try {
    await post(`room/${s.r}/join`, { device: s.d, secret: s.s, name: await seal(keys.text, nameLabel(s.d), name.trim().slice(0, 24)), invite: inv.invite });
    const a = await post<Answer>(`room/${s.r}/sync`, { since: 0, push: [] }, `${s.d}.${s.s}`);
    const rows = await read(keys, a.items);
    await locked(async () => {
      const now = Date.now();
      const here = values();
      const m = merge(here, rows, s.d, now, (n) => newId(now + n));
      Object.keys(here).filter((k) => !(k in m.values)).forEach((k) => put(k, null));
      Object.entries(m.values).forEach(([k, v]) => put(k, v));
      saveItems(m.items);
      localStorage.setItem(LINK_STATE, JSON.stringify({ ...s, c: a.rev }));
    });
  } catch (e) {
    if (e instanceof LinkFailed) throw e;
    const refused = e instanceof Status && e.status < 500 && e.status !== 429;
    if (refused) attempt = null;
    throw new LinkFailed(e instanceof Status && e.error === 'full' ? 'full' : refused ? 'code' : 'net');
  }
  attempt = null;
  if (old) void post(`room/${old.r}/remove`, { device: old.d }, `${old.d}.${old.s}`).catch(() => {});
  ping();
  await syncNow();
}

/** This phone leaves; its drinks stay here and on the dock. */
export async function unlink() {
  const s = state();
  forget();
  if (s) await post(`room/${s.r}/remove`, { device: s.d }, `${s.d}.${s.s}`).catch(() => {});
}
