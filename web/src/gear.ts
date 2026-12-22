// The shopping page (gear.html): what the machine uses up, and the scale. Amazon's affiliate rules allow these links on a
// public web page but not in an app that is in no app store, so the phone app only ever links to the page itself.
import type { Profile } from './machine';

/** The owner's Amazon.it affiliate tag ("something-21"). Empty = plain links, no affiliate wording. */
export const AMAZON_TAG: string = '';

export type GearId = 'filter' | 'clean' | 'descale' | 'scale';
/** Amazon.it product codes (ASIN), checked by the owner. Without one the item keeps its advice and shows no link. */
export const ASIN: Record<GearId, string> = { filter: '', clean: '', descale: '', scale: '' };

export const amazonUrl = (asin: string, tag = AMAZON_TAG) =>
  /^[A-Z0-9]{10}$/.test(asin) ? `https://www.amazon.it/dp/${asin}${tag ? `?tag=${encodeURIComponent(tag)}` : ''}` : '';

/** No Mini guide lists a water filter (docs/luxe-mini-facts.md). */
export const gearFor = (p: Pick<Profile, 'isMini'>): GearId[] => (p.isMini ? ['clean', 'descale', 'scale'] : ['filter', 'clean', 'descale', 'scale']);
/** White vinegar for a descale: 500 ml in the full-size manual, 475 ml in the Mini guides. */
export const vinegarMl = (p: Pick<Profile, 'isMini'>) => (p.isMini ? 475 : 500);

export const gearUrl = (model: string) => `${import.meta.env.BASE_URL}gear.html?m=${model}`;
