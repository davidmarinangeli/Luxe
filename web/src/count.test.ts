import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { from, who } from './count';

describe('who opens Luxe', () => {
  it('knows new from back without an id', () => {
    expect(who(null, 100, false)).toBe('new');
    expect(who(null, 100, true)).toBe('known');
    expect(who(-1, 100, true)).toBe('known');
    expect([100, 101, 106, 107, 129, 130].map((d) => who(100, d, true))).toEqual(['new', 'back', 'back', 'week', 'week', 'month']);
  });
  it('names the kind of place, never the page', () => {
    expect(from('?from=reddit', '')).toBe('reddit');
    expect(from('?l', 'https://www.reddit.com/')).toBe('linkedin');
    expect(from('?r=&utm_source=x', '')).toBe('reddit');
    expect(from('?lang=it', '')).toBe('direct');
    expect(from('?from=<script>', '')).toBe('direct');
    expect(from('', 'https://www.reddit.com/r/NinjaLuxeCafe/')).toBe('reddit');
    expect(from('', 'https://out.reddit.com/')).toBe('reddit');
    expect(from('', 'https://notreddit.com/')).toBe('other');
    expect(from('', 'https://www.linkedin.com/')).toBe('linkedin');
    expect(from('', 'android-app://com.linkedin.android/')).toBe('linkedin');
    expect(from('', 'https://www.google.co.uk/')).toBe('google');
    expect(from('', 'https://github.com/')).toBe('github');
    expect(from('', 'https://davidmarinangeli.github.io/Luxe/gear.html')).toBe('direct');
  });
});

describe('what is sent', () => {
  const box = new Map<string, string>();
  const calls: unknown[] = [];
  let host = 'davidmarinangeli.github.io', up = true, nav: object = {};
  beforeEach(() => {
    box.clear(); calls.length = 0; host = 'davidmarinangeli.github.io'; up = true; nav = {};
    vi.resetModules();
    vi.stubGlobal('localStorage', { getItem: (k: string) => box.get(k) ?? null, setItem: (k: string, v: string) => box.set(k, v), removeItem: (k: string) => box.delete(k) });
    vi.stubGlobal('document', { referrer: 'https://www.reddit.com/', addEventListener: () => {} });
    vi.stubGlobal('fetch', async (_: string, o: { body: string }) => { calls.push(JSON.parse(o.body)); return { ok: up }; });
  });
  afterEach(() => { vi.unstubAllGlobals(); vi.useRealTimers(); });
  const visit = async () => {
    vi.stubGlobal('location', { hostname: host, search: '' });
    vi.stubGlobal('navigator', nav);
    vi.resetModules();
    const m = await import('./count');
    m.startCount();
    await new Promise((r) => setTimeout(r, 0));
    return m;
  };
  it('counts a day once, and the next day as back', async () => {
    await visit(); await visit();
    expect(calls).toEqual([{ open: 'new', from: 'reddit' }]);
    box.set('count.first', String(Number(box.get('count.first')) - 1)); box.delete('count.open');
    await visit();
    expect(calls[1]).toEqual({ open: 'back' });
  });
  it('counts one shot a day', async () => {
    const m = await visit();
    await m.countShot(); await m.countShot();
    expect(calls.slice(1)).toEqual([{ shot: 1 }]);
  });
  it('tries again on the next visit after a miss', async () => {
    up = false; await visit(); up = true; await visit(); await visit();
    expect(calls).toHaveLength(2);
    expect(calls[1]).toEqual({ open: 'new', from: 'reddit' });
  });
  it('sends nothing when switched off, with a privacy signal, or outside the real site', async () => {
    box.set('count.on', 'off'); await visit(); box.clear();
    nav = { globalPrivacyControl: true }; await visit();
    nav = { doNotTrack: '1' }; await visit(); nav = {};
    host = 'localhost'; const m = await visit(); await m.countShot();
    expect(calls).toEqual([]);
    expect([...box.keys()]).toEqual([]);
  });
});
