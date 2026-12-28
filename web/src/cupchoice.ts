// Which cup a drink is served in: `cup.<drink id>`, else `cup` for every drink, else the glass. Kept like any other setting, so a backup holds it.
import { CUPS, type Cup } from './cups';
import { del, get, set, storeKeys } from './store';

/** Set once somebody has seen that there are other cups, so the first screen shows it off only once. */
const SEEN = 'cup.seen';
export const cupsSeen = () => get(SEEN) === '1';
export const sawCups = () => { if (!cupsSeen()) set(SEEN, '1'); };
/** Where the cup stood on the screen it was tapped on, in the window: the next screen starts from there. */
export const flight: { from: { x: number; y: number; unit: number } | null; id: string; back: boolean } = { from: null, id: '', back: false };

const known = (v: string | null): Cup | null => (CUPS.includes(v as Cup) ? (v as Cup) : null);
export const cupOf = (id: string): Cup => known(get(`cup.${id}`)) ?? known(get('cup')) ?? 'glass';
export const setCup = (id: string, c: Cup) => set(`cup.${id}`, c);
/** One cup for everything: the picks made drink by drink go. */
export function setCupForAll(c: Cup) { storeKeys().filter((k) => k.startsWith('cup.') && k !== SEEN).forEach(del); set('cup', c); }
