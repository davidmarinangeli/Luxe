// Settings kept on the phone, under the same keys as the Android app's `setting` table.
import { useState } from 'preact/hooks';

export const get = (k: string) => localStorage.getItem(k);
export const set = (k: string, v: string) => localStorage.setItem(k, v);

export function useSetting(k: string, fallback: string): [string, (v: string) => void] {
  const [v, setV] = useState(get(k) ?? fallback);
  return [v, (n: string) => { set(k, n); setV(n); }];
}

/** No beans on the web yet: grind belongs to scope "none", like the phone app before the first bean. */
export const mineKey = (drink: string) => `grind.mine.none.${drink}`;
export const recKey = (drink: string) => `grind.rec.none.${drink}`;
export const DEFAULT_GRIND = 13;
