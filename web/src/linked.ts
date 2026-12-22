// Dock and phones kept in step (Linked.kt on the phone). Screens first: the relay and the real pairing come once the
// design is approved; until then these keys are only filled by the screenshots.
import { get, set } from './store';
export const LINK_ON = 'link.on'; // the dock's name once linked
export const LINK_FRESH = 'link.fresh'; // JSON {drinkId: "from whom"}: arrived from another device, not opened here
export const SIGNATURE = 'link.sign';
export const PHONE_NAME = 'link.phone';
export const fresh = (): Record<string, string> => { try { return JSON.parse(get(LINK_FRESH) ?? '{}'); } catch { return {}; } };
export const hasFresh = () => Object.keys(fresh()).length > 0;
export const pairInHash = (hash: string) => /^#pair=([A-Za-z0-9_-]+)/.exec(hash)?.[1] ?? null;
export const setSignature = (n: string) => set(SIGNATURE, n.trim());
