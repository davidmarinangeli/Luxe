import { describe, expect, it } from 'vitest';
import { LINKS, gearFor } from './gear';

describe('what to buy', () => {
  it('links each item to its own Amazon short link', () => {
    const urls = Object.values(LINKS);
    for (const u of urls) expect(u).toMatch(/^https:\/\/link\.amazon\/[A-Za-z0-9]+$/);
    expect(new Set(urls).size).toBe(4);
  });
  it('offers no water filter for a Mini', () => {
    expect(gearFor({ isMini: true })).not.toContain('filter');
    expect(gearFor({ isMini: false })).toContain('filter');
  });
});
