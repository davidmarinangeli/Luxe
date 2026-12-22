import { describe, expect, it } from 'vitest';
import { AMAZON_TAG, ASIN, amazonUrl, gearFor } from './gear';

describe('what to buy', () => {
  it('links only a real product code, with the tag when there is one', () => {
    expect(amazonUrl('')).toBe('');
    expect(amazonUrl('B0ABCDEFGH', '')).toBe('https://www.amazon.it/dp/B0ABCDEFGH');
    expect(amazonUrl('B0ABCDEFGH', 'luxe-21')).toBe('https://www.amazon.it/dp/B0ABCDEFGH?tag=luxe-21');
  });
  it('has well-formed codes and tag', () => {
    for (const a of Object.values(ASIN)) expect(a).toMatch(/^([A-Z0-9]{10})?$/);
    expect(AMAZON_TAG).toMatch(/^([a-z0-9-]+-21)?$/);
  });
  it('offers no water filter for a Mini', () => {
    expect(gearFor({ isMini: true })).not.toContain('filter');
    expect(gearFor({ isMini: false })).toContain('filter');
  });
});
