// Which cup a drink is served in: `cup.<drink id>`, else `cup` for every drink, else the glass. Kept like any other setting, so a backup holds it.
import { CUPS, type Cup } from './cups';
import { del, get, set, storeKeys } from './store';

/** Where the cup stood on the screen it was tapped on, in the window: the next screen starts from there. */
export const flight: { from: { x: number; y: number; unit: number } | null; id: string; back: boolean } = { from: null, id: '', back: false };

const known = (v: string | null): Cup | null => (CUPS.includes(v as Cup) ? (v as Cup) : null);
export const cupOf = (id: string): Cup => known(get(`cup.${id}`)) ?? known(get('cup')) ?? 'glass';
export const setCup = (id: string, c: Cup) => set(`cup.${id}`, c);
/** One cup for everything: the picks made drink by drink go. */
export function setCupForAll(c: Cup) { storeKeys().filter((k) => k.startsWith('cup.')).forEach(del); set('cup', c); }

// Tapping the cup is the only way to the others, so the first screen says it now and then: on the first, third and fifth opening of the app,
// and never again once the cups were seen.
const NUDGE = 'nudge.cup';
let due: boolean | undefined;
/** Whether this opening is one of those. Counts it, the first time it is asked. */
export function nudgeDue(): boolean {
  if (due !== undefined) return due;
  if (get(NUDGE) === 'done') return (due = false);
  const n = Number(get(NUDGE) ?? 0) + 1; set(NUDGE, n >= 5 ? 'done' : String(n));
  return (due = n % 2 === 1);
}
/** Said once, or the cups were [seen]: not again before the next opening, or never. */
export function nudged(seen: boolean) { due = false; if (seen && get(NUDGE) !== 'done') set(NUDGE, 'done'); }
