import { beforeEach, describe, expect, it } from 'vitest';
import { LANGS, setLang } from './i18n';
import { M, drinkById, profileOf } from './machine';
import { glassOf } from './glass';
import { guideSteps, sentences, artsOf } from './guidesteps';
import { set } from './store';

const all = Object.keys(M.profiles).map((k) => k.split('-') as [string, string]);
beforeEach(() => { localStorage.clear(); setLang('en'); });

describe('the guide\'s steps', () => {
  it('opens the espresso up into its six steps', () => {
    const g = guideSteps(drinkById('espresso_single')!, profileOf('es601', 'eu'));
    expect(g.steps.map((s) => s.key)).toEqual(['basket', 'grind', 'tamp', 'lock', 'select', 'brew']);
    expect(g.pours.every((x) => x === 5)).toBe(true);
  });
  it('is complete for every drink of every machine, in every language', () => {
    for (const lang of LANGS) {
      setLang(lang);
      for (const [model, region] of all) {
        const p = profileOf(model, region);
        for (const id of p.drinks) {
          const d = drinkById(id)!, g = guideSteps(d, p), at = `${lang} ${model}-${region} ${id}`;
          expect(g.steps.length, at).toBeGreaterThan(1);
          for (const s of g.steps) {
            expect(s.short && s.title && s.beats.length, `${at} ${s.title}`).toBeTruthy();
            expect(/_[a-z]+_|%\d|undefined|NaN/.test([s.short, s.title, s.why, ...s.beats.map((b) => b.text)].join(' ')), `${at} ${s.title}: ${s.beats.map((b) => b.text)}`).toBe(false);
          }
          expect(g.pours.length, at).toBe(glassOf(d).layers.length);
          expect(g.pours.every((x) => x >= 0 && x < g.steps.length), at).toBe(true);
        }
      }
    }
  });
  it('keeps where a recipe pours its shot', () => {
    const g = guideSteps(drinkById('cr_caramel_macchiato')!, profileOf('es601', 'eu'));
    const brew = g.steps.find((s) => s.key === 'brew')!;
    expect(brew.beats.length).toBeGreaterThan(1);
    expect(brew.beats[0].art).toBe('glass');
  });
  it('the single variant brews the single and halves the milk', () => {
    const d = drinkById('recipe_latte')!, p = profileOf('es601', 'eu');
    const milk = () => guideSteps(d, p).steps.find((s) => s.key === 'jug')!.title;
    const dbl = milk();
    set('recipe.single.recipe_latte', 'yes');
    expect(guideSteps(d, p).base?.id).toBe('espresso_single');
    expect(milk()).not.toBe(dbl);
  });
  it('cuts sentences, not abbreviations or decimals', () => {
    expect(sentences('Milch, z. B. Hafer. Dann 2.5 cm.')).toEqual(['Milch, z. B. Hafer.', 'Dann 2.5 cm.']);
  });
});

describe('the picture goes with the sentence', () => {
  // The same table as GuidePicsTest on the phone.
  it.each([['gs_filter_size', ['size']], ['gs_filter_strength', ['dots']], ['gs_filter_grind', ['wheel', 'panel']], ['gs_filter_brew', ['turn', 'start']], ['gs_hw_go', ['start']], ['cs_ice_milk', ['pour']], ['cs_af_glass', ['cup']]])('%s', (k, arts) => {
    expect(artsOf(k, false, false, false)).toEqual(arts);
  });
  it('the jug pours only once there is milk in it', () => {
    expect(artsOf('rs_pour', false, false, true)).toEqual(['pour']);
    expect(artsOf('cs_chai_pour', false, false, false)).toEqual(['cup']);
  });
});
