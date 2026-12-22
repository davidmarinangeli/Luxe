import { describe, expect, it } from 'vitest';
import { STORES, amazonUrl, gearFor, storeFor } from './gear';

describe('what to buy', () => {
  it('links only a real product code, with the tag when there is one', () => {
    const store = { host: 'www.amazon.it', tag: '', asin: { scale: 'B0ABCDEFGH', clean: 'nope' } };
    expect(amazonUrl(store, 'filter')).toBe('');
    expect(amazonUrl(store, 'clean')).toBe('');
    expect(amazonUrl(store, 'scale')).toBe('https://www.amazon.it/dp/B0ABCDEFGH');
    expect(amazonUrl({ ...store, tag: 'luxe-21' }, 'scale')).toBe('https://www.amazon.it/dp/B0ABCDEFGH?tag=luxe-21');
  });
  it('sends Italy to Amazon.it and everyone else to Amazon.com', () => {
    expect(storeFor('Europe/Rome')).toBe(STORES.it);
    expect(storeFor('America/New_York')).toBe(STORES.us);
    expect(storeFor('Europe/Berlin')).toBe(STORES.us);
  });
  it('has well-formed codes, and tags of the right programme', () => {
    for (const s of Object.values(STORES)) for (const a of Object.values(s.asin)) expect(a).toMatch(/^[A-Z0-9]{10}$/);
    expect(STORES.it.tag).toMatch(/^([a-z0-9-]+-21)?$/);
    expect(STORES.us.tag).toMatch(/^([a-z0-9-]+-20)?$/);
  });
  it('offers no water filter for a Mini', () => {
    expect(gearFor({ isMini: true })).not.toContain('filter');
    expect(gearFor({ isMini: false })).toContain('filter');
  });
});
