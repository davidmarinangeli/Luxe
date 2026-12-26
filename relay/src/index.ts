// The relay between a Luxe dock and its phones. It keeps opaque, encrypted rows and hands them over; the key never
// reaches it (docs/linked-phones.md). Room = one dock and its phones. Pair = one short code, alive for ten minutes.
// Beside it, the web app's visit totals (tally.ts).
import { DurableObject } from 'cloudflare:workers';
import { Tally, counted, rightKey } from './tally';
import { PAGE, PAGE_HEADERS } from './page';
export { Tally };

interface Env {
  ROOM: DurableObjectNamespace<Room>; PAIR: DurableObjectNamespace<Pair>; SLOW: RateLimit; ROOM_RATE: RateLimit;
  TALLY: DurableObjectNamespace<Tally>; COUNT_RATE: RateLimit;
  /** The password of the numbers page, a repository secret. Without it nobody can read them. */
  STATS_KEY?: string;
}

const OFFER_MS = 10 * 60_000;
const IDLE_ROOM_MS = 400 * 86_400_000;
/** A dock that never linked a phone (or unlinked them all) and went quiet. It opens a new room when it needs one. */
const LONELY_ROOM_MS = 30 * 86_400_000;
const MAX_BODY = 512 * 1024;
const MAX_BLOB = 24 * 1024;
const MAX_ITEMS = 3000;
const MAX_DEVICES = 12;
const MAX_PUSH = 100;
const TOKEN = /^[A-Za-z0-9_-]{16,64}$/;

type Row = Record<string, SqlStorageValue>;
type Body = Record<string, unknown>;
class Refused extends Error { constructor(public status: number, public why: string) { super(why); } }

const reply = (body: unknown, status = 200) => new Response(typeof body === 'string' ? body : JSON.stringify(body), {
  status,
  headers: {
    'Content-Type': 'application/json',
    'Access-Control-Allow-Origin': '*', 'Access-Control-Allow-Headers': 'Authorization, Content-Type',
    'Access-Control-Allow-Methods': 'POST, OPTIONS', 'Access-Control-Max-Age': '86400', 'Cache-Control': 'no-store',
  },
});
const token = (v: unknown): string => { if (typeof v !== 'string' || !TOKEN.test(v)) throw new Refused(400, 'bad'); return v; };
const blob = (v: unknown, max = MAX_BLOB): string => {
  if (typeof v !== 'string' || !v || v.length > max || !/^[A-Za-z0-9_-]+$/.test(v)) throw new Refused(400, 'bad');
  return v;
};
async function sha(text: string) {
  const d = new Uint8Array(await crypto.subtle.digest('SHA-256', new TextEncoder().encode(text)));
  return [...d].map((b) => b.toString(16).padStart(2, '0')).join('');
}

export default {
  async fetch(req: Request, env: Env): Promise<Response> {
    if (req.method === 'OPTIONS') return reply({});
    const path = new URL(req.url).pathname;
    if (path === '/stats' && req.method === 'GET') return new Response(PAGE, { headers: PAGE_HEADERS });
    if ((path === '/v1/count' || path === '/v1/stats') && req.method === 'POST') return totals(path === '/v1/count', req, env);
    const m = /^\/v1\/(room|pair)\/([A-Za-z0-9_-]{16,64})\/([a-z]+)$/.exec(path);
    if (!m || req.method !== 'POST') return reply({ error: 'not_found' }, 404);
    try {
      const [, kind, id, op] = m;
      if (op === 'create' || op === 'join' || op === 'look' || op === 'claim') {
        const { success } = await env.SLOW.limit({ key: req.headers.get('CF-Connecting-IP') ?? 'local' });
        if (!success) throw new Refused(429, 'slow_down');
      } else if (kind === 'room') {
        // Far above what a full house needs (every device asks three times a minute, plus once per change).
        const { success } = await env.ROOM_RATE.limit({ key: id });
        if (!success) throw new Refused(429, 'slow_down');
      }
      if (Number(req.headers.get('Content-Length') ?? 0) > MAX_BODY) throw new Refused(413, 'too_big');
      const text = await req.text();
      if (text.length > MAX_BODY) throw new Refused(413, 'too_big');
      let body: Body;
      try { body = JSON.parse(text); } catch { throw new Refused(400, 'bad'); }
      if (!body || typeof body !== 'object') throw new Refused(400, 'bad');
      const auth = /^Bearer (.+)$/.exec(req.headers.get('Authorization') ?? '')?.[1] ?? '';
      const out = kind === 'room'
        ? await env.ROOM.get(env.ROOM.idFromName(id)).call(op, auth, text)
        : await env.PAIR.get(env.PAIR.idFromName(id)).call(op, auth, text);
      return reply(out.body, out.status);
    } catch (e) {
      if (e instanceof Refused) return reply({ error: e.why }, e.status);
      console.error(e);
      return reply({ error: 'failed' }, 500);
    }
  },
} satisfies ExportedHandler<Env>;

/** One more visit, or (with the password) every day's totals. The address only feeds the rate limit, which keeps no record. */
async function totals(add: boolean, req: Request, env: Env): Promise<Response> {
  try {
    const { success } = await (add ? env.COUNT_RATE : env.SLOW).limit({ key: req.headers.get('CF-Connecting-IP') ?? 'local' });
    if (!success) return reply({ error: 'slow_down' }, 429);
    const tally = env.TALLY.get(env.TALLY.idFromName('web'));
    if (!add) {
      const given = /^Bearer (.+)$/.exec(req.headers.get('Authorization') ?? '')?.[1] ?? '';
      if (!(await rightKey(given, env.STATS_KEY))) return reply({ error: env.STATS_KEY ? 'wrong_key' : 'no_key_set' }, 403);
      return reply({ today: new Date().toISOString().slice(0, 10), rows: await tally.read() });
    }
    const text = await req.text();
    const keys = text.length > 200 ? null : counted(text);
    if (!keys) return reply({ error: 'bad' }, 400);
    await tally.add(keys);
    return reply({});
  } catch (e) {
    console.error(e);
    return reply({ error: 'failed' }, 500);
  }
}

/** Refusals cross the object's boundary as values: a thrown class would lose its type. */
type Out = { status: number; body: string };
async function answer(f: () => Body | Promise<Body>): Promise<Out> {
  try { return { status: 200, body: JSON.stringify(await f()) }; } catch (e) {
    if (e instanceof Refused) return { status: e.status, body: JSON.stringify({ error: e.why }) };
    throw e;
  }
}

export class Room extends DurableObject<Env> {
  private sql = this.ctx.storage.sql;

  /** Tables are made by `create` only, so asking about a room that never was leaves nothing behind. */
  private exists() { return [...this.sql.exec("SELECT 1 FROM sqlite_master WHERE name = 'device'")].length > 0; }

  call(op: string, auth: string, text: string): Promise<Out> {
    return answer(async () => {
      const b = JSON.parse(text) as Body;
      if (op === 'create') return this.create(b);
      if (!this.exists()) throw new Refused(410, 'gone');
      if (op === 'join') return this.join(b);
      const [id, secret] = auth.split('.');
      const hash = await sha(secret ?? '');
      const me = [...this.sql.exec<Row>('SELECT * FROM device WHERE id = ?', id ?? '')][0];
      if (!me || me.hash !== hash) throw new Refused(410, 'gone');
      if (Date.now() - Number(me.seen) > 45_000) {
        this.sql.exec('UPDATE device SET seen = ? WHERE id = ?', Date.now(), id);
      }
      if (Date.now() - Number(me.seen) > 86_400_000 || (await this.ctx.storage.getAlarm()) == null) await this.ctx.storage.setAlarm(Date.now() + this.keepFor());
      if (op === 'sync') return this.sync(b);
      if (op === 'invite') {
        if (!me.owner) throw new Refused(403, 'owner_only');
        this.sql.exec('DELETE FROM invite WHERE until < ?', Date.now());
        this.sql.exec('INSERT OR REPLACE INTO invite VALUES (?, ?)', await sha(token(b.invite)), Date.now() + OFFER_MS);
        return {};
      }
      if (op === 'remove') {
        const who = token(b.device);
        // The dock can unlink any phone, a phone only itself.
        if (!me.owner && who !== id) throw new Refused(403, 'owner_only');
        this.sql.exec('DELETE FROM device WHERE id = ? AND owner = 0', who);
        return { devices: this.devices() };
      }
      throw new Refused(404, 'not_found');
    });
  }

  private async create(b: Body): Promise<Body> {
    const id = token(b.device), hash = await sha(token(b.secret)), name = blob(b.name, 400);
    if (this.exists()) throw new Refused(409, 'taken');
    this.sql.exec(`
      CREATE TABLE device (id TEXT PRIMARY KEY, hash TEXT NOT NULL, name TEXT NOT NULL, owner INTEGER NOT NULL, seen INTEGER NOT NULL, joined INTEGER NOT NULL);
      CREATE TABLE item (id TEXT PRIMARY KEY, rev INTEGER NOT NULL, blob TEXT NOT NULL);
      CREATE INDEX item_rev ON item (rev);
      CREATE TABLE invite (hash TEXT PRIMARY KEY, until INTEGER NOT NULL);`);
    this.sql.exec('INSERT INTO device VALUES (?, ?, ?, 1, ?, ?)', id, hash, name, Date.now(), Date.now());
    await this.ctx.storage.setAlarm(Date.now() + LONELY_ROOM_MS);
    return {};
  }

  private async join(b: Body): Promise<Body> {
    const id = token(b.device), hash = await sha(token(b.secret)), name = blob(b.name, 400), invite = await sha(token(b.invite));
    const known = [...this.sql.exec<Row>('SELECT hash FROM device WHERE id = ?', id)][0];
    if (known) { // the answer to a first try got lost: same phone, same secret
      if (known.hash === hash) return {};
      throw new Refused(409, 'taken');
    }
    const ok = [...this.sql.exec('DELETE FROM invite WHERE hash = ? AND until >= ? RETURNING hash', invite, Date.now())].length > 0;
    if (!ok) throw new Refused(403, 'expired');
    if (Number(this.sql.exec<Row>('SELECT COUNT(*) AS n FROM device').one().n) >= MAX_DEVICES) throw new Refused(403, 'full');
    this.sql.exec('INSERT INTO device VALUES (?, ?, ?, 0, ?, ?)', id, hash, name, Date.now(), Date.now());
    return {};
  }

  private keepFor() { return Number(this.sql.exec<Row>('SELECT COUNT(*) AS n FROM device').one().n) > 1 ? IDLE_ROOM_MS : LONELY_ROOM_MS; }

  /** Ages, not times: the devices' clocks need not agree with this one. */
  private devices() {
    const now = Date.now();
    return [...this.sql.exec<Row>('SELECT * FROM device ORDER BY joined DESC')]
      .map((d) => ({ id: d.id, name: d.name, owner: d.owner === 1, seenAgo: now - Number(d.seen), joinedAgo: now - Number(d.joined) }));
  }

  /** Takes changes made on top of the row the relay holds (`base`); a stale one is refused and the newer row handed back. */
  private sync(b: Body): Body {
    const since = Number(b.since ?? 0);
    if (!Number.isInteger(since) || since < 0 || !Array.isArray(b.push) || b.push.length > MAX_PUSH) throw new Refused(400, 'bad');
    const push = (b.push as Body[]).map((p) => {
      if (!p || typeof p !== 'object' || !Number.isInteger(p.base)) throw new Refused(400, 'bad');
      return { id: token(p.id), base: p.base as number, blob: blob(p.blob) };
    });
    let rev = Number(this.sql.exec<Row>('SELECT COALESCE(MAX(rev), 0) AS n FROM item').one().n);
    // Counting reads every row, and rows read are what the free plan runs out of: only when something is sent.
    let count = push.length ? Number(this.sql.exec<Row>('SELECT COUNT(*) AS n FROM item').one().n) : 0;
    const done: { id: string; rev: number }[] = [];
    const mine = new Set<string>();
    const stale = new Set<string>();
    this.ctx.storage.transactionSync(() => {
      for (const p of push) {
        const cur = [...this.sql.exec<Row>('SELECT rev FROM item WHERE id = ?', p.id)][0];
        if ((cur ? Number(cur.rev) : 0) !== p.base) { stale.add(p.id); continue; }
        if (!cur && ++count > MAX_ITEMS) throw new Refused(413, 'full');
        this.sql.exec('INSERT OR REPLACE INTO item VALUES (?, ?, ?)', p.id, ++rev, p.blob);
        done.push({ id: p.id, rev }); mine.add(p.id);
      }
    });
    const items = [...this.sql.exec<Row>('SELECT id, rev, blob FROM item WHERE rev > ? ORDER BY rev', since)].filter((i) => !mine.has(i.id as string));
    for (const id of stale) {
      if (items.some((i) => i.id === id)) continue;
      const cur = [...this.sql.exec<Row>('SELECT id, rev, blob FROM item WHERE id = ?', id)][0];
      if (cur) items.push(cur); else throw new Refused(410, 'gone'); // built on a row this room never had
    }
    return { rev, done, items, devices: this.devices() };
  }

  /** Nobody came back for over a year (a month, with no phone linked). */
  async alarm() {
    const last = this.exists() ? Number(this.sql.exec<Row>('SELECT COALESCE(MAX(seen), 0) AS n FROM device').one().n) : 0;
    const keep = this.exists() ? this.keepFor() : 0;
    if (Date.now() - last >= keep - 86_400_000) await this.ctx.storage.deleteAll();
    else await this.ctx.storage.setAlarm(last + keep);
  }
}

/** One typed code: two public keys, a proof and one encrypted answer pass through, then it is gone. */
export class Pair extends DurableObject<Env> {
  call(op: string, auth: string, text: string): Promise<Out> {
    return answer(async () => {
      const b = JSON.parse(text) as Body;
      const kv = this.ctx.storage.kv;
      const alive = Number(kv.get('until') ?? 0) >= Date.now();
      if (op === 'create') {
        const hash = await sha(token(auth)), pub = blob(b.pub, 120);
        if (alive) throw new Refused(409, 'taken');
        kv.put('until', Date.now() + OFFER_MS); kv.put('hash', hash); kv.put('pub', pub);
        kv.delete('claim'); kv.delete('box');
        await this.ctx.storage.setAlarm(Date.now() + OFFER_MS);
        return {};
      }
      if (!alive) throw new Refused(404, 'expired');
      if (op === 'look') return { pub: kv.get('pub') };
      if (op === 'claim') {
        const claim = { pub: blob(b.pub, 120), proof: blob(b.proof, 64) };
        if (kv.get('claim')) throw new Refused(409, 'taken');
        kv.put('claim', claim);
        return {};
      }
      if (op === 'box') return { box: kv.get('box') ?? null };
      if ((await sha(auth)) !== kv.get('hash')) throw new Refused(403, 'not_yours');
      if (op === 'state') return { claim: kv.get('claim') ?? null };
      if (op === 'answer') { kv.put('box', blob(b.box, 600)); return {}; }
      if (op === 'close') { await this.ctx.storage.deleteAll(); return {}; }
      throw new Refused(404, 'not_found');
    });
  }

  async alarm() { await this.ctx.storage.deleteAll(); }
}
