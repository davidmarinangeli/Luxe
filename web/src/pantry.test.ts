// The Menu's rules, the same as PantryTest on the phone.
import { beforeEach, describe, expect, it } from 'vitest';
import { have, keepMenuMode, menuDrinks, menuGroups, missing, needsText, showAll, tick } from './pantry';
import { profileOf } from './machine';
import { get, setSandbox } from './store';

const p = profileOf('es601', 'eu');
beforeEach(() => setSandbox({}));

describe('the Menu', () => {
  it('starts on every recipe and stays there when the first ingredient is ticked', () => {
    expect(showAll()).toBe(true);
    keepMenuMode();
    tick('oat', true);
    expect(showAll()).toBe(true);
  });
  it('starts on My inventory for someone who already keeps one', () => {
    tick('oat', true);
    keepMenuMode();
    expect(get('menu.all')).toBe('0');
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
