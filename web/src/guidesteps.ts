// One line of steps for the whole drink: what goes in the glass, the coffee, the milk, the finish. The recipe's own
// steps (steps.ts) with the espresso's six opened up in place, each told as two or three things to do, with why.
import { currentLang, num, t } from './i18n';
import { M, drinkById, type Drink, type Profile } from './machine';
import { baseMilk, brewSteps, espressoBase, recipeSteps, type Step } from './steps';
import { pours as myPours } from './mine';
import { glassOf } from './glass';
import { get, mineKey, num0, recKey, tempKey } from './store';

/** The picture that goes with a sentence. */
export type Art = 'basket' | 'wheel' | 'panel' | 'tamp' | 'lock' | 'select' | 'brew' | 'jug' | 'froth' | 'frothgo' | 'size' | 'dots' | 'start' | 'turn' | 'glass' | 'cup' | 'pour';
export interface Beat { text: string; art: Art }
export type Phase = 'glass' | 'coffee' | 'milk' | 'finish';
export interface GStep {
  key: 'basket' | 'grind' | 'tamp' | 'lock' | 'select' | 'brew' | 'jug' | 'froth' | 'other';
  phase: Phase; short: string; title: string; beats: Beat[]; why?: string;
  /** A froth step the machine ends with its three beeps: the guide listens for them. */
  ear?: boolean;
}
export const PHASES: Record<Phase, string> = { glass: 'g_s_glass', coffee: 'fact_coffee', milk: 'fact_milk', finish: 'g_s_finish' };

/** A step's detail as its sentences, one thing to do each (never cut after a single letter: "z. B."). */
export const sentences = (s: string) => s.split(/(?<!(?:^|[\s(])\p{L}\.)(?<=[.:;])\s+(?=[\p{Lu}*¿¡])/u).map((x) => x.trim()).filter(Boolean)
  .reduce<string[]>((a, x) => (a.length && x.length < 6 ? [...a.slice(0, -1), `${a[a.length - 1]} ${x}`] : [...a, x]), []); // "Temp: LO." is one
/** A basket's name inside a sentence; German keeps its capital. */
const low = (s: string) => (currentLang() === 'de' ? s : s.toLowerCase());

/** A step's name on the line of steps, from its title's key. */
const SHORT: [RegExp, string][] = [
  [/basket/, 'step_short_basket'], [/_size$/, 'g_s_size'], [/filter_strength$/, 'strength'], [/filter_grind$/, 'g_s_grind'], [/_tamp$/, 'step_short_tamp'],
  [/^gs_wand_purge$/, 'g_s_ready'], [/^gs_wand_heat$|_temp$/, 'g_s_heat'], [/_clean$/, 'g_s_clean'], [/^gs_hw_go$/, 'h2_start'],
  [/^gs_froth_type$/, 'fact_milk'], [/^gs_froth_go$|^rs_froth$|stretch|_shake$/, 'g_s_froth'], [/jug/, 'rc_tag_jug'],
  [/coldbrew$|filter_classic$|filter_brew$|_brew$/, 'step_short_brew'], [/^gs_ice$/, 'g_s_ice'], [/pour$|strain$|tray$/, 'g_s_pour'],
  [/milk$/, 'fact_milk'], [/_mix$|_stir$/, 'g_s_stir'], [/top$|foam$|finish$/, 'g_s_finish'], [/_cup$|_tea$/, 'g_s_cup'], [/glass$|paste$|sugar$|vanilla$|shaker$/, 'g_s_glass'],
];
const shortOf = (k = '') => (k === 'gs_hw_temp' ? 'g_s_temp' : k === 'cs_shk_shake' || k === 'cs_em_shake' ? 'g_s_finish' : SHORT.find(([r]) => r.test(k))?.[1]);

function coffeeSteps(b: Drink, p: Profile, own: Step | undefined): GStep[] {
  const grind = num0(mineKey(b.id, undefined, p.grindMax)) ?? num0(recKey(b.id, undefined, p.grindMax)) ?? p.grindDefault;
  const rec = num0(recKey(b.id, undefined, p.grindMax));
  const dots = Number(get(`strength.${b.id}`) ?? b.defaultStrength);
  const titles = brewSteps(b, dots, grind, rec, p).map((s) => s.title);
  const pro = p.integratedTamper;
  const word = t(b.id.startsWith('ristretto_') ? 'menu_ristretto' : b.id.startsWith('lungo_') ? 'menu_lungo' : b.kind === 'americano' ? 'menu_americano' : b.kind === 'cold_pressed' ? 'menu_cold_pressed' : 'menu_espresso');
  const s = (key: GStep['key'], short: string, title: string, beats: [string, Art][], why: string): GStep =>
    ({ key, phase: 'coffee', short: t(short), title, beats: beats.map(([text, art]) => ({ text, art })), why });
  // A recipe that says where its shot goes (on the syrup, aside, over ice) says it here, in place of "your cup".
  const into = own && own.k !== 'rs_brew' ? sentences(own.detail).map((x): [string, Art] => [x, 'glass']) : [[t('gb_brew_1'), 'brew'] as [string, Art]];
  return [
    s('basket', 'step_short_basket', titles[0], [
      [t('gb_basket_1', low(t(M.baskets[b.basket ?? 'double'].name))), 'basket'],
      ...(pro ? [] : [[t('gb_basket_2'), 'basket'] as [string, Art]]),
      [t('gb_basket_3'), 'basket']], t('gw_basket')),
    s('grind', 'g_s_grind', titles[1], [
      [t('gb_grind_1', grind), 'wheel'],
      [b.doseG ? t('gb_grind_2g', num(b.doseG)) : t('gb_grind_2'), 'panel']],
    rec == null ? t('gw_grind_none') : rec === grind ? t('gw_grind_same', grind) : t('gw_grind_own', rec, grind)),
    s('tamp', 'step_short_tamp', titles[2], pro
      ? [[t('gb_tamp_pro_1'), 'tamp'], [t('gb_tamp_pro_2'), 'tamp']]
      : [[t('gb_tamp_1'), 'tamp'], [t('gb_tamp_2'), 'tamp'], [t(b.basket === 'luxe' ? 'gb_tamp_quad' : 'gb_tamp_3'), 'tamp']], t(pro ? 'gw_tamp_pro' : 'gw_tamp')),
    s('lock', 'step_short_lock', titles[3], [[t('gb_lock_1'), 'lock'], [t('gb_lock_2'), 'lock']], t('gw_lock')),
    s('select', 'step_short_select', titles[4], [[t('gb_select_1', word), 'select'], [t('gb_select_2', '•'.repeat(dots)), 'select']], t('gw_select')),
    s('brew', 'step_short_brew', t('g_brew_title'), [...into, [t('gb_brew_2'), 'brew']], b.kind === 'americano' ? `${t('timer_water')}.` : t('gw_brew')),
  ];
}

function frothBeats(r: Step, d: Drink, p: Profile): Beat[] {
  if (r.k === 'gs_froth_go') return sentences(`${r.detail}`).map((text) => ({ text, art: 'frothgo' }));
  const name = t(M.froths[r.foam!]);
  return [
    { text: t(d.mine ? (d.mine.plant ? 'gb_froth_plant' : 'gb_froth_dairy') : 'gb_froth_1'), art: 'froth' },
    { text: t('gb_froth_2'), art: 'jug' },
    { text: t(p.isMini ? 'gb_froth_3_plus' : 'gb_froth_3', name), art: 'frothgo' },
  ];
}

/** The espresso a drink brews ([single]: the recipe's single variant). */
export function guideBase(d: Drink, p: Profile, single = get(`recipe.single.${d.id}`) === 'yes') {
  if (['espresso', 'americano', 'cold_pressed'].includes(d.kind)) return { base: d, canSingle: false, single: false };
  const dbl = espressoBase(d);
  const canSingle = dbl?.id === 'espresso_double' && p.singleBasket && !d.mine;
  return { base: canSingle && single ? drinkById('espresso_single') : dbl, canSingle, single: canSingle && single };
}

/** The picture of each sentence of a step outside the espresso: the button it names, else the glass, away from the machine. */
export function artsOf(k: string, froth: boolean, jug: boolean, milky: boolean): Art[] {
  if (froth || k === 'gs_froth_type') return ['froth'];
  if (jug) return ['jug'];
  if (/basket/.test(k)) return ['basket'];
  if (k === 'gs_filter_size') return ['size'];
  if (k === 'gs_filter_strength') return ['dots'];
  if (k === 'gs_filter_grind') return ['wheel', 'panel'];
  if (k === 'gs_filter_tamp') return ['tamp'];
  if (k === 'gs_filter_brew') return ['turn', 'start'];
  if (k === 'gs_hw_go') return ['start'];
  if (/^rs_(filter_classic|coldbrew)$/.test(k)) return ['size', 'start'];
  return [/_milk$/.test(k) || (milky && /pour$/.test(k)) ? 'pour' : 'cup'];
}

/** The steps, the espresso among them, and for each layer of the glass the step that pours it. */
export function guideSteps(d: Drink, p: Profile): { steps: GStep[]; base?: Drink; pours: number[] } {
  const { base, single } = guideBase(d, p);
  const m0 = baseMilk(d) ?? d.mine?.milk, milk = m0 != null && single ? Math.round(m0 / 2) : m0;
  const grind = base ? num0(mineKey(base.id, undefined, p.grindMax)) ?? num0(recKey(base.id, undefined, p.grindMax)) ?? p.grindDefault : null;
  const src: Step[] = base === d ? [{ title: '', detail: '', guide: true, k: 'rs_brew' }] : recipeSteps(d, base, milk, grind, get(tempKey()) ?? 'M', p);
  const out: GStep[] = [];
  const at: number[] = []; // recipe step → our step
  const firstCoffee = src.findIndex((r) => r.guide || /filter|coldbrew|_brew$/.test(r.k ?? ''));
  src.forEach((r, i) => {
    if (r.basket && base) { at[i] = out.length; return; } // opened up with the shot
    if (r.guide && base) { out.push(...coffeeSteps(base, p, base === d ? undefined : r)); at[i] = out.length - 1; return; }
    at[i] = out.length;
    const k = r.k ?? '', milky = /jug|froth|wand/.test(k);
    const phase: Phase = milky ? 'milk' : /filter|coldbrew|_brew$|^gs_ice$|^rs_basket$/.test(k) ? 'coffee' : i < firstCoffee ? 'glass' : 'finish';
    const arts = artsOf(k, !!r.froth, (!!r.jug || /jug/.test(k)) && p.frothMode !== 'manual', src.slice(0, i).some((x) => x.froth || /stretch|wand/.test(x.k ?? '')));
    out.push({
      key: r.froth ? 'froth' : r.jug ? 'jug' : 'other', phase, title: r.title, ear: r.froth,
      short: t(shortOf(k) ?? (i === src.length - 1 ? 'g_s_finish' : i < firstCoffee ? 'g_s_glass' : 'g_s_pour')),
      beats: r.froth ? frothBeats(r, d, p) : sentences(r.detail).map((text, n) => ({ text, art: arts[Math.min(n, arts.length - 1)] })),
      why: r.jug ? t('gw_jug') : r.froth ? t(r.foam === 'cold_foam' ? 'gw_froth_cold' : 'gw_froth') : undefined,
    });
  });
  const spec = glassOf(d), last = src.length - 1;
  const raw = d.mine ? myPours(d.mine) : d.kind === 'recipe' ? spec.layers.map((_, i) => d.pours?.[i] ?? last) : spec.layers.map(() => last);
  return { steps: out, base, pours: raw.map((x) => at[Math.max(0, Math.min(last, x))] ?? out.length - 1) };
}
