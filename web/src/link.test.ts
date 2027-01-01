import { beforeEach, describe, expect, it, vi } from 'vitest';
import V from './linkvectors.json';
import W from './backupvector.json';
import { agree, b64, cleanCode, open, packInvite, readInvite, roomKeys, rowId, seal, stretch, unb64 } from './linkcrypto';
import { join, scan, shared, take, type Items, type Row } from './linkmerge';
import { fromShareCode, shareCode, type MyDrink } from './mine';
import { backupJson, restoreJson } from './store';

/** The same file is read by LinkTest.kt: dock and phone must agree to the byte. */
describe('what the dock and the phone must do alike', () => {
  it('derives, seals and packs the same', async () => {
    const k = await roomKeys(unb64(V.secret));
    expect(await rowId(k, V.rowName)).toBe(V.rowId);
    expect(await seal(k.text, V.rowId, V.plain, unb64(V.iv))).toBe(V.sealed);
    expect(await open(k.text, V.rowId, V.sealed)).toBe(V.plain);
    await expect(open(k.text, 'another row', V.sealed)).rejects.toThrow();
    expect(packInvite({ room: V.room, secret: unb64(V.secret), invite: V.invite })).toBe(V.qr);
    expect(readInvite(V.qr)).toEqual({ room: V.room, secret: unb64(V.secret), invite: V.invite });
    for (const bad of ['', 'x', V.qr.slice(4), '!!']) expect(readInvite(bad)).toBeNull();
    const s = await stretch(V.code);
    expect([b64(s.key), s.slot]).toEqual([V.stretched, V.slot]);
    const a = await agree(unb64(V.exchange), s.key, unb64(V.dockPub), unb64(V.phonePub));
    expect([a.proof, b64(a.box)]).toEqual([V.proof, V.box]);
    expect(cleanCode(' k7m2-4qpx ')).toBe(V.code);
  });
  it('shares only drinks and inventory', () => {
    V.shared.yes.forEach((k) => expect(shared(k), k).toBe(true));
    V.shared.no.forEach((k) => expect(shared(k), k).toBe(false));
  });
  it.each(V.scan)('notes changes: $name', (c) => {
    const items = structuredClone(c.items) as unknown as Items;
    expect(scan(c.values as unknown as Record<string, string>, items, c.me, c.now)).toBe(c.changed);
    expect(items).toEqual(c.after);
  });
  it.each(V.take)('settles: $name', (c) => {
    const items = structuredClone(c.items) as unknown as Items;
    expect(take(items, c.row as Row)).toBe(c.follow);
    expect(items).toEqual(c.after);
  });
});

describe('a phone joining', () => {
  const row = (k: string, v: string | null, t = 5): Row => ({ k, v, t, by: 'dock', rev: t });
  const go = (values: Record<string, string>, rows: Row[]) => join(values, rows, 'me', 100, (n) => `my_copy${n}`);
  it('adds its drinks and loses none', () => {
    const r = go({ 'mydrink.my_a': 'A', 'mydrink.my_b': 'B here', 'mydrink.my_c': 'C', 'mydrink.my_d': 'D' },
      [row('mydrink.my_b', 'B there'), row('mydrink.my_c', 'C'), row('mydrink.my_d', null, 900), row('mydrink.my_e', 'E')]);
    expect(r.values).toEqual({ 'mydrink.my_a': 'A', 'mydrink.my_b': 'B there', 'mydrink.my_copy0': 'B here', 'mydrink.my_c': 'C', 'mydrink.my_d': 'D', 'mydrink.my_e': 'E' });
    expect(r.items['mydrink.my_d']).toEqual({ v: 'D', t: 901, by: 'me', rev: 900, p: 1 });
    expect(r.items['mydrink.my_c'].p).toBeUndefined();
  });
  it('takes the dock\'s inventory plus what only it had', () => {
    const here = { 'inv.oat': '1', 'inv.milk': '0', 'inv.ice': '0', 'inv.oat.note': 'Oatly' };
    expect(go(here, [row('inv.ice', '1'), row('inv.cocoa', '1')]).values).toEqual({ 'inv.ice': '1', 'inv.cocoa': '1', 'inv.oat': '1', 'inv.oat.note': 'Oatly' });
    expect(go(here, [row('mydrink.my_a', 'A')]).values).toEqual({ ...here, 'mydrink.my_a': 'A' });
  });
});

describe('around it', () => {
  beforeEach(() => localStorage.clear());
  it('keeps the link out of backups', () => {
    localStorage.setItem('link.state', 'key'); localStorage.setItem('theme', 'dark');
    const file = backupJson();
    expect(file).not.toContain('link.state');
    restoreJson(file.replace('"theme"', '"link.state": "evil", "theme"'));
    expect(localStorage.getItem('link.state')).toBe('key');
  });
  it('opens a file the phone app can open too (same vector as BackupTest.kt)', () => {
    localStorage.clear();
    expect(restoreJson(JSON.stringify(W))).toBe(2);
    expect(localStorage.getItem('strength.espresso_single')).toBe('2');
    expect(localStorage.getItem('audio.mic')).toBeNull();
    expect(localStorage.getItem('link.state')).toBeNull();
  });

  it('keeps the Gemini key out of backups, and still restores an older file that has one', () => {
    localStorage.setItem('gemini.key', 'secret'); localStorage.setItem('theme', 'dark');
    const file = backupJson();
    expect(file).not.toContain('secret');
    localStorage.clear();
    restoreJson(file.replace('"theme"', '"gemini.key": "old", "theme"'));
    expect(localStorage.getItem('gemini.key')).toBe('old');
  });
  it('signs a shared drink, and keeps the first author', () => {
    const d: MyDrink = { id: 'my_a', name: 'Latte', base: 'espresso_double', milk: 100, froth: 'thin', ice: false, plant: false, cup: [], top: [] };
    expect(fromShareCode(shareCode(d))!.by).toBeUndefined();
    const got = fromShareCode(shareCode(d, ' Giulia '))!;
    expect(got.by).toBe('Giulia');
    expect(fromShareCode(shareCode(got, 'David'))!.by).toBe('Giulia');
  });
});

/** Against a real relay: RELAY=http://localhost:8799 npx vitest run src/link.test.ts (relay/: npm run dev). */
const RELAY = (globalThis as unknown as { process: { env: Record<string, string | undefined> } }).process.env.RELAY;
describe.skipIf(!RELAY)('with a relay', () => {
  it('two phones and a dock end up the same', async () => {
    vi.stubEnv('VITE_RELAY', RELAY!);
    const { link, syncNow, unlink, fresh, isLinked } = await import('./linked');
    const post = async (p: string, b: unknown, auth?: string) => (await fetch(`${RELAY}/v1/${p}`, { method: 'POST', body: JSON.stringify(b), headers: auth ? { Authorization: `Bearer ${auth}` } : {} })).json();
    const rnd = () => b64(crypto.getRandomValues(new Uint8Array(16)));
    const secret = crypto.getRandomValues(new Uint8Array(32)), room = rnd(), dock = `${rnd()}`, pass = rnd();
    await post(`room/${room}/create`, { device: dock, secret: pass, name: 'eA' });
    const invite = async () => { const i = rnd(); await post(`room/${room}/invite`, { invite: i }, `${dock}.${pass}`); return packInvite({ room, secret, invite: i }); };
    const swap = (to: Record<string, string>) => { const was: Record<string, string> = {}; for (let i = 0; i < localStorage.length; i++) { const k = localStorage.key(i)!; was[k] = localStorage.getItem(k)!; } localStorage.clear(); Object.entries(to).forEach(([k, v]) => localStorage.setItem(k, v)); return was; };

    localStorage.setItem('mydrink.my_a', 'from one');
    await link(await invite(), 'One');
    let one = swap({ 'mydrink.my_b': 'from two', 'inv.oat': '1' });
    await link(await invite(), 'Two');
    expect(localStorage.getItem('mydrink.my_a')).toBe('from one');
    expect(fresh()).toEqual({}); // what was already there is not news
    localStorage.setItem('mydrink.my_a', 'edited by two');
    await syncNow();
    let two = swap(one);
    await syncNow();
    expect(localStorage.getItem('mydrink.my_a')).toBe('edited by two');
    expect([localStorage.getItem('mydrink.my_b'), localStorage.getItem('inv.oat')]).toEqual(['from two', '1']);
    expect(fresh()).toEqual({ my_b: 'Two' });
    localStorage.removeItem('mydrink.my_b');
    await syncNow();
    one = swap(two);
    await syncNow();
    expect(localStorage.getItem('mydrink.my_b')).toBeNull();
    // The dock unlinks this phone: it notices, and keeps its drinks.
    await post(`room/${room}/remove`, { device: JSON.parse(localStorage.getItem('link.state')!).d }, `${dock}.${pass}`);
    await syncNow();
    expect([isLinked(), localStorage.getItem('mydrink.my_a')]).toEqual([false, 'edited by two']);
    two = swap(one);
    await unlink();
    expect(isLinked()).toBe(false);
    void two;
    await expect(link('ABCD2345', 'x')).rejects.toMatchObject({ why: 'code' });
  }, 30_000);
});
