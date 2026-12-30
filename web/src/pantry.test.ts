// The Menu's rules, the same as PantryTest on the phone.
import { beforeEach, describe, expect, it } from 'vitest';
import { allDrinks, have, makeable, menuDrinks, menuGroups, missing, needsText, tick } from './pantry';
import { profileOf } from './machine';
import { setSandbox } from './store';

const p = profileOf('es601', 'eu');
beforeEach(() => setSandbox({}));

describe('the Menu', () => {
  it('has in My kitchen only what can be made, what uses most of it first', () => {
    const drinks = () => makeable(allDrinks(p), have());
    const before = drinks().map((d) => d.id);
    expect(before).toContain('espresso_double');
    expect(before).not.toContain('cr_brown_sugar');
    for (const i of ['oat', 'brown_sugar', 'cinnamon']) tick(i, true);
    const after = drinks();
    expect(after.map((d) => d.id)).toContain('cr_brown_sugar');
    expect(after.every((d) => !missing(d, have()).length)).toBe(true);
    const n = after.map((d) => (d.needs ?? []).length);
    expect(n).toEqual([...n].sort((a, b) => b - a));
  });
  it('holds every recipe once, the ones that lack the least first', () => {
    const all = menuDrinks(p), groups = menuGroups(all, have());
    expect(groups.flatMap((g) => g.items.map((d) => d.id)).sort()).toEqual(all.map((d) => d.id).sort());
    for (const g of groups) {
      const n = g.items.map((d) => missing(d, have()).length);
      expect(n).toEqual([...n].sort((a, b) => a - b));
    }
    expect(groups[groups.length - 1].kind).toBe('mine');
  });
  it('names one or two missing items and counts more', () => {
    const lacks = (id: string) => needsText(missing(menuDrinks(p).find((d) => d.id === id)!, have()));
    expect(lacks('cr_spanish_latte')).toBe('condensed milk');
    expect(lacks('cr_honey_cinnamon')).toBe('honey, cinnamon');
    expect(lacks('cr_pumpkin_cream')).toMatch(/ \+ 4 more$/);
    expect(lacks('recipe_latte')).toBeNull();
  });
});
