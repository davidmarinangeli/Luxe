import { describe, expect, it } from 'vitest';
import { drinkById, profileOf } from './machine';
import { recipeSteps } from './steps';

describe('Ninja Luxe Café Mini profiles', () => {
  it('ES301 US manual wand keeps hot milk recipes and 60-step grind scale', () => {
    const p = profileOf('es301', 'us');
    expect(p.code).toBe('ES301');
    expect(p.isMini).toBe(true);
    expect(p.grindMax).toBe(60);
    expect(p.grindNudgeClicks).toBe(2);
    expect(p.frothMode).toBe('manual');
    expect(p.froths).toEqual([]);
    expect(p.frothChoices).toEqual(['steamed', 'thin', 'thick']);
    expect(p.singleBasket).toBe(false);
    expect(p.quadBasket).toBe(false);
    expect(p.hasAmericano).toBe(false);
    expect(p.hasTempButton).toBe(true);
    expect(p.hasMilkTempSetting).toBe(false);
    expect(p.filterSizes).toEqual(['S', 'S+', 'M', 'M+']);

    expect(p.drinks).toContain('recipe_cappuccino');
    expect(p.drinks).toContain('recipe_latte');
    expect(p.drinks).toContain('cr_cortado');
    expect(p.drinks).toContain('froth_thin');
    expect(p.drinks).not.toContain('froth_cold');
    expect(p.drinks).not.toContain('cr_sweet_cream');
    expect(p.drinks).not.toContain('cold_pressed_double');
    expect(p.drinks).not.toContain('espresso_quad');
    expect(p.drinks).not.toContain('americano_double');

    const cap = recipeSteps(drinkById('recipe_cappuccino')!, drinkById('espresso_double'), 150, 18, 'M', p);
    expect(cap).toHaveLength(5);
    expect(cap[3].froth).toBe(false);

    const frothGuide = recipeSteps(drinkById('froth_thin')!, undefined, undefined, null, 'M', p);
    expect(frothGuide).toHaveLength(5);
    expect(frothGuide.every((s) => !s.froth)).toBe(true);
  });

  it('ES351 uses ES352 code in EU/UK and exposes 3 AutoFroth presets', () => {
    const eu = profileOf('es351', 'eu');
    expect(eu.code).toBe('ES352');
    expect(eu.grindMax).toBe(60);
    expect(eu.frothMode).toBe('auto');
    expect(eu.froths).toEqual(['steamed', 'thin', 'thick']);
    expect(eu.singleBasket).toBe(true);
    expect(eu.hasAmericano).toBe(true);
    expect(eu.hasMilkTempSetting).toBe(true);

    const us = profileOf('es351', 'us');
    expect(us.code).toBe('ES351');
    expect(us.singleBasket).toBe(false);
    expect(us.hasAmericano).toBe(false);
  });
});
