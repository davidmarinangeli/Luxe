// The shopping page (gear.html): what the machine uses up, and the scale. Amazon's affiliate rules allow these links on a
// public web page but not in an app that is in no app store, so the phone app only ever links to the page itself.
import type { Profile } from './machine';

export type GearId = 'filter' | 'clean' | 'descale' | 'scale';
type Store = {
  host: string;
  /** The owner's affiliate tag in this store's programme ("something-21" in Italy, "-20" in the US). Empty = plain links. */
  tag: string;
  /** Product codes in this store, checked by the owner. Without one the item keeps its advice and shows no link. */
  asin: Partial<Record<GearId, string>>;
};
/**
 * Two stores: Italy, and Amazon.com for everyone else. Amazon's OneLink (set in the US account, nothing to do here) sends
 * an Amazon.com link on to the visitor's own store and credits the owner there.
 */
export const STORES: Record<'it' | 'us', Store> = {
  it: { host: 'www.amazon.it', tag: '', asin: {} },
  us: { host: 'www.amazon.com', tag: '', asin: {} },
};

/** Where the visitor is, by their clock's time zone: the page asks nothing and sends nothing. */
export const storeFor = (timeZone: string): Store =>
  (/^Europe\/(Rome|San_Marino|Vatican)$/.test(timeZone) ? STORES.it : STORES.us);

export const amazonUrl = (store: Store, id: GearId) => {
  const asin = store.asin[id] ?? '';
  return /^[A-Z0-9]{10}$/.test(asin) ? `https://${store.host}/dp/${asin}${store.tag ? `?tag=${encodeURIComponent(store.tag)}` : ''}` : '';
};

/** No Mini guide lists a water filter (docs/luxe-mini-facts.md). */
export const gearFor = (p: Pick<Profile, 'isMini'>): GearId[] => (p.isMini ? ['clean', 'descale', 'scale'] : ['filter', 'clean', 'descale', 'scale']);
/** White vinegar for a descale: 500 ml in the full-size manual, 475 ml in the Mini guides. */
export const vinegarMl = (p: Pick<Profile, 'isMini'>) => (p.isMini ? 475 : 500);

export const gearUrl = (model: string) => `${import.meta.env.BASE_URL}gear.html?m=${model}`;
