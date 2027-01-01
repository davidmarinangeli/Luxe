// The shopping page (gear.html): what the machine uses up, and the scale. Amazon's affiliate rules allow these links on a
// public web page but not in an app that is in no app store, so the phone app only ever links to the page itself.
import { URL_BASE } from './guest';
import type { Profile } from './machine';
import { shell } from './shell';

export type GearId = 'filter' | 'clean' | 'descale' | 'scale';
/**
 * The owner's own short links from Amazon's SiteStripe (they carry his affiliate tag). One link serves every visitor: with
 * Amazon's "global earnings" an Amazon.it affiliate's SiteStripe link opens the visitor's local store and credits him there
 * (US, Canada, UK, Germany, France, Italy, Spain, Netherlands, Poland, Sweden). Never rebuild these as /dp/ links.
 */
export const LINKS: Record<GearId, string> = {
  filter: 'https://link.amazon/B0gHIVJWV', // B0FR4J1NX2, 15 filter inserts
  clean: 'https://link.amazon/B0h4gN1Wz', // B0H4T1RD28, cleaning tablets
  descale: 'https://link.amazon/B0jm96XJn', // B0CX9BVT8Z, citric acid sachets
  scale: 'https://link.amazon/B0agDhTcf', // B0GHXTRVC8, Huajun
};

/** No Mini guide lists a water filter (docs/luxe-mini-facts.md). */
export const gearFor = (p: Pick<Profile, 'isMini'>): GearId[] => (p.isMini ? ['clean', 'descale', 'scale'] : ['filter', 'clean', 'descale', 'scale']);
/** White vinegar for a descale: 500 ml in the full-size manual, 475 ml in the Mini guides. */
export const vinegarMl = (p: Pick<Profile, 'isMini'>) => (p.isMini ? 475 : 500);

/** In the iPhone app the page is the website's: the app itself carries no shop link. */
export const gearUrl = (model: string) => `${shell ? URL_BASE : import.meta.env.BASE_URL}gear.html?m=${model}`;
