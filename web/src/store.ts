// What the phone keeps, under the same keys as the Android app's `setting` table and `shot` rows.
import { useEffect, useState } from 'preact/hooks';
import type { Shot } from './coach';
import { drinkById, type Drink, type Profile } from './machine';

export const get = (k: string) => localStorage.getItem(k);
export const set = (k: string, v: string) => { localStorage.setItem(k, v); emit(); };

const subs = new Set<() => void>();
const emit = () => subs.forEach((f) => f());
/** Re-render on any change to the store (settings or shots). */
export function useStore() {
  const [, tick] = useState(0);
  useEffect(() => { const f = () => tick((n) => n + 1); subs.add(f); return () => { subs.delete(f); }; }, []);
}

export function useSetting(k: string, fallback: string): [string, (v: string) => void] {
  useStore();
  return [get(k) ?? fallback, (n: string) => set(k, n)];
}

/** No beans on the web yet: everything belongs to scope "none", like the phone app before the first bean. */
export const SCOPE = 'none';
export const mineKey = (drink: string) => `grind.mine.${SCOPE}.${drink}`;
export const recKey = (drink: string) => `grind.rec.${SCOPE}.${drink}`;
export const tempKey = `temp.${SCOPE}`;
export const DEFAULT_GRIND = 13;
export const num0 = (k: string) => { const v = get(k); return v == null ? null : Number(v); };

export function shots(): Shot[] {
  try { return JSON.parse(get('shots') ?? '[]') as Shot[]; } catch { return []; }
}
function saveShots(list: Shot[]) { set('shots', JSON.stringify(list)); }
export function addShot(s: Omit<Shot, 'id'>): Shot {
  const list = shots();
  const shot = { ...s, id: list.reduce((m, x) => Math.max(m, x.id), 0) + 1 } as Shot;
  saveShots([...list, shot]);
  return shot;
}
export function updateShot(id: number, patch: Partial<Shot>) { saveShots(shots().map((s) => (s.id === id ? { ...s, ...patch } : s))); }
export function deleteShot(id: number) { saveShots(shots().filter((s) => s.id !== id)); }

// ----- Usual (data/Usual.kt): the five drinks made most in the last 30 days, starters fill the gaps -----
const DAY = 86_400_000;
export const MADE_KEY = 'made';
export interface Pick { drink: Drink; count: number; last: number | null; suggested: boolean }
const parseMade = (raw: string | null) => (raw ?? '').split(';').map((e) => { const at = e.lastIndexOf('@'); return at > 0 ? [e.slice(0, at), Number(e.slice(at + 1))] as [string, number] : null; }).filter(Boolean) as [string, number][];
export function addMade(id: string, now = Date.now()) {
  const keep = parseMade(get(MADE_KEY)).filter(([, at]) => now - at <= 30 * DAY);
  set(MADE_KEY, [...keep, [id, now]].map(([i, a]) => `${i}@${a}`).join(';'));
}
export function picks(p: Profile, now = Date.now()): Pick[] {
  const since = now - 30 * DAY;
  const recent = shots().filter((s) => s.atMillis >= since);
  const events: [string, number][] = [
    ...recent.map((s) => [s.recipeId ?? s.drinkId, s.atMillis] as [string, number]),
    ...parseMade(get(MADE_KEY)).filter(([id, at]) => at >= since && !recent.some((s) => s.recipeId === id && at >= s.atMillis && at - s.atMillis <= 3_600_000)),
  ];
  const by = new Map<string, number[]>();
  events.forEach(([id, at]) => by.set(id, [...(by.get(id) ?? []), at]));
  const ranked = [...by.entries()]
    .map(([id, ts]): Pick => ({ drink: drinkById(id)!, count: ts.length, last: Math.max(...ts), suggested: false }))
    .filter((x) => x.drink && p.drinks.includes(x.drink.id))
    .sort((a, b) => b.count - a.count || (b.last ?? 0) - (a.last ?? 0))
    .slice(0, 5);
  const taken = new Set(ranked.map((x) => x.drink.id));
  const starters = [p.singleBasket ? 'espresso_single' : 'espresso_double', 'espresso_double', 'recipe_cappuccino',
    p.singleBasket ? 'americano_single' : 'americano_double', 'recipe_latte', 'cold_pressed_double', 'froth_thick'];
  for (const id of starters) {
    if (ranked.length >= 5) break;
    if (taken.has(id) || !p.drinks.includes(id)) continue;
    taken.add(id);
    ranked.push({ drink: drinkById(id)!, count: 0, last: null as number | null, suggested: true });
  }
  return ranked;
}

// ----- Backup: every key this app keeps, as one JSON file (the browser may clear storage; there is no account) -----
export function backupJson(): string {
  const data: Record<string, string> = {};
  for (let i = 0; i < localStorage.length; i++) { const k = localStorage.key(i)!; data[k] = localStorage.getItem(k)!; }
  return JSON.stringify({ app: 'luxe-web', version: 1, at: new Date().toISOString(), data }, null, 1);
}
/** Restores a backup; returns the number of shots in it, or null when the file is not a Luxe backup. */
export function restoreJson(text: string): number | null {
  try {
    const b = JSON.parse(text);
    if (b?.app !== 'luxe-web' || typeof b.data !== 'object') return null;
    for (const [k, v] of Object.entries(b.data)) if (typeof v === 'string') localStorage.setItem(k, v);
    emit();
    return shots().length;
  } catch { return null; }
}
