// Which side wins (LinkMerge.kt on the phone, same cases in linkvectors.json). Pure: no storage, no network.
/** One shared setting as last agreed or changed here. `v` null: deleted. `p`: not yet taken by the relay. */
export interface Item { v: string | null; t: number; by: string; rev: number; p?: 1 }
export type Items = Record<string, Item>;
export type Values = Record<string, string>;
/** A row as another device wrote it. */
export interface Row { k: string; v: string | null; t: number; by: string; rev: number }

/** Stage one: the owner's drinks and the inventory. Beans, settings and the log follow. */
const SHARED = /^(mydrink\.[A-Za-z0-9_]{1,40}|inv\.[a-z0-9_]{1,40}(\.note)?)$/;
export const MAX_VALUE = 8000;
export const shared = (k: string) => SHARED.test(k);
const isDrink = (k: string) => k.startsWith('mydrink.');

/** Notes what changed here since the last look: edits, new ones, deletions. True when something did. */
export function scan(values: Values, items: Items, me: string, now: number): boolean {
  let changed = false;
  const note = (k: string, v: string | null) => {
    const old = items[k];
    items[k] = { v, t: Math.max(now, (old?.t ?? 0) + 1), by: me, rev: old?.rev ?? 0, p: 1 };
    changed = true;
  };
  for (const [k, v] of Object.entries(values)) if (shared(k) && v.length <= MAX_VALUE && items[k]?.v !== v) note(k, v);
  for (const [k, i] of Object.entries(items)) if (i.v != null && !(k in values)) note(k, null);
  return changed;
}

/**
 * Takes a row from the relay into [items]: the latest edit wins, the higher device id on a tie. Returns true when the
 * value here must follow. A row that loses keeps ours, to be sent again on top of it.
 */
export function take(items: Items, r: Row): boolean {
  const mine = items[r.k];
  if (mine && (mine.t > r.t || (mine.t === r.t && mine.by > r.by))) { items[r.k] = { ...mine, rev: r.rev, p: 1 }; return false; }
  items[r.k] = { v: r.v, t: r.t, by: r.by, rev: r.rev };
  return (mine?.v ?? null) !== r.v;
}

/**
 * A phone joining: its own drinks are added to the dock's and none is lost (one that differs from the dock's under the same
 * id becomes a copy). The inventory is the dock's, plus what only the phone had ticked. Returns the values to keep here.
 */
export function join(values: Values, rows: Row[], me: string, now: number, newId: (n: number) => string): { items: Items; values: Values } {
  const items: Items = {};
  const out: Values = {};
  const theirs = new Map(rows.map((r) => [r.k, r]));
  for (const r of rows) {
    items[r.k] = { v: r.v, t: r.t, by: r.by, rev: r.rev };
    if (r.v != null) out[r.k] = r.v;
  }
  const stocked = rows.some((r) => !isDrink(r.k) && r.v != null);
  let copies = 0;
  for (const k of Object.keys(values).filter(shared).sort()) {
    const v = values[k], r = theirs.get(k);
    if (v.length > MAX_VALUE) { out[k] = v; continue; }
    if (r?.v != null) {
      if (r.v === v || !isDrink(k)) continue;
      const copy = `mydrink.${newId(copies++)}`;
      out[copy] = v;
      items[copy] = { v, t: now, by: me, rev: 0, p: 1 };
    } else if (isDrink(k) || !stocked || v !== '0') {
      out[k] = v;
      items[k] = { v, t: Math.max(now, (r?.t ?? 0) + 1), by: me, rev: r?.rev ?? 0, p: 1 };
    }
  }
  return { items, values: out };
}
