// SVG port of Vetrina.kt's DrinkGlass / StagedGlass and glassOf / recipeGlass: same vessels, sizes and layers.
import { drinkById, type Drink } from './machine';
import type { Cup } from './cups';
import { cupOf } from './cupchoice';
import { hasMilk, layers as myLayers, type MyDrink } from './mine';

const L = {
  coffee: '#3E2416', crema: '#C98A4B', americano: '#6A4129', filter: '#4A3220', coldBrew: '#2E1E14', milk: '#E6D8C2',
  foam: '#F7F2EA', matcha: '#8DB36B', ice: 'rgba(185,198,206,.55)', water: 'rgba(185,211,224,.55)', cocoa: '#5A3424',
  syrup: '#9A6638', tea: '#8A4E24', chai: '#B07A4C', condensed: '#EBDDBF', gelato: '#F3E9D2',
  pistachio: '#A8B86A', lavender: '#B7A2CC', pumpkin: '#E0A86A',
};
type Vessel = 'cup' | 'mug' | 'tall' | 'tumbler';
export interface Layer { f: number; color: string; ice?: boolean; label?: string }
export type Topping = 'cream' | 'drizzle' | 'cocoa' | 'cinnamon' | 'shavings' | 'nuts';
export interface GlassSpec { vessel: Vessel; w: number; h: number; layers: Layer[]; hot: boolean; toppings?: Topping[];
  /** How much coffee the basket makes, in doubles: the size of an espresso's, americano's or cold-pressed's cup. */
  size?: number;
  cup?: Cup }
const g = (vessel: Vessel, w: number, h: number, layers: Layer[], hot = true): GlassSpec => ({ vessel, w, h, layers, hot });
const l = (f: number, color: string, ice = false, label?: string): Layer => ({ f, color, ice, label });
const top = (spec: GlassSpec, ...toppings: Topping[]): GlassSpec => ({ ...spec, toppings });

function recipeGlass(id: string): GlassSpec {
  switch (id) {
    case 'recipe_cappuccino': return g('cup', 64, 50, [l(.30, L.coffee), l(.26, L.milk), l(.30, L.foam)]);
    case 'recipe_latte': return g('tall', 46, 74, [l(.18, L.coffee), l(.60, L.milk), l(.10, L.foam)]);
    case 'recipe_cafe_au_lait': return g('mug', 52, 60, [l(.42, L.filter), l(.40, L.milk)]);
    case 'recipe_cold_brew_foam': return g('tumbler', 48, 70, [l(.56, L.coldBrew, true), l(.26, L.foam)], false);
    case 'recipe_hot_cocoa': return g('mug', 52, 60, [l(.58, L.cocoa), l(.22, L.foam)]);
    case 'cr_matcha_cloud': return g('tumbler', 48, 70, [l(.52, L.ice, true), l(.30, L.matcha)], false);
    case 'cr_matcha_hot': return g('mug', 52, 60, [l(.68, L.matcha), l(.12, L.foam)]);
    case 'cr_matcha_iced': return g('tumbler', 48, 70, [l(.16, L.matcha), l(.48, L.milk, true), l(.16, L.foam)], false);
    case 'cr_brown_sugar': return g('tumbler', 48, 70, [l(.10, L.syrup), l(.46, L.milk, true), l(.24, L.coffee)], false);
    case 'cr_sweet_cream': return g('tumbler', 48, 70, [l(.56, L.coldBrew, true), l(.26, L.foam)], false);
    case 'cr_cortado': return g('tumbler', 46, 46, [l(.40, L.coffee), l(.30, L.milk), l(.10, L.foam)]);
    case 'cr_marocchino': return g('tumbler', 44, 48, [l(.08, L.cocoa), l(.34, L.coffee), l(.20, L.milk), l(.18, L.foam)]);
    case 'cr_mocha': return g('mug', 52, 60, [l(.16, L.cocoa, false, 'rc_l_chocolate'), l(.20, L.coffee), l(.36, L.milk), l(.10, L.foam)]);
    case 'cr_honey_cinnamon': return g('tall', 46, 72, [l(.08, L.syrup, false, 'rc_l_honey'), l(.18, L.coffee), l(.50, L.milk), l(.10, L.foam)]);
    case 'cr_caramel_macchiato': return g('tall', 46, 74, [l(.08, L.syrup, false, 'rc_l_vanilla'), l(.46, L.milk), l(.14, L.coffee), l(.12, L.foam)]);
    case 'cr_affogato': return g('cup', 62, 46, [l(.42, L.gelato, false, 'rc_l_gelato'), l(.28, L.coffee)]);
    case 'cr_shakerato': return g('tumbler', 46, 58, [l(.50, L.coffee), l(.20, L.crema, false, 'rc_l_foam')], false);
    case 'cr_freddo_cappuccino': return g('tumbler', 48, 70, [l(.42, L.coffee, true), l(.34, L.foam)], false);
    case 'cr_spanish_latte': return g('tumbler', 48, 70, [l(.10, L.condensed, false, 'rc_l_condensed'), l(.22, L.coffee), l(.46, L.milk, true)], false);
    case 'cr_oatmeal_cookie': return g('tumbler', 48, 70, [l(.08, L.syrup, false, 'rc_l_vanilla'), l(.22, L.coffee, true), l(.50, L.milk, false, 'rc_l_oat')], false);
    case 'cr_espresso_tonic': return g('tumbler', 48, 70, [l(.54, L.water, true, 'rc_l_tonic'), l(.24, L.coffee)], false);
    case 'cr_dirty_chai': return g('tumbler', 48, 70, [l(.22, L.chai, false, 'rc_l_chai'), l(.38, L.milk, true), l(.18, L.coffee)], false);
    case 'cr_london_fog': return g('mug', 52, 60, [l(.40, L.tea, false, 'rc_l_tea'), l(.28, L.milk), l(.12, L.foam)]);
    case 'cr_ice_cubes': return g('tumbler', 48, 62, [l(.66, L.coffee, true)], false);
    case 'cr_cookie_butter': return g('tall', 46, 74, [l(.10, L.syrup, false, 'rc_l_cookie_butter'), l(.18, L.coffee), l(.48, L.milk), l(.12, L.foam)]);
    case 'cr_white_mocha': return g('tall', 46, 74, [l(.12, L.condensed, false, 'rc_l_white_choc'), l(.18, L.coffee), l(.46, L.milk), l(.12, L.foam)]);
    case 'cr_pistachio_latte': return top(g('tumbler', 48, 70, [l(.12, L.pistachio, false, 'rc_l_pistachio'), l(.20, L.coffee), l(.46, L.milk, true)], false), 'nuts');
    case 'cr_dirty_matcha': return g('tumbler', 48, 70, [l(.18, L.matcha), l(.40, L.milk, true), l(.20, L.coffee)], false);
    case 'cr_proffee': return g('tumbler', 48, 70, [l(.54, L.milk, true, 'rc_l_protein'), l(.24, L.coffee)], false);
    case 'cr_espresso_martini': return g('tumbler', 46, 58, [l(.56, L.coffee), l(.20, L.crema, false, 'rc_l_foam')], false);
    case 'cr_maple_latte': return g('tall', 46, 72, [l(.08, L.syrup, false, 'rc_l_maple'), l(.18, L.coffee), l(.50, L.milk), l(.10, L.foam)]);
    case 'cr_cheesecake_foam': return g('tumbler', 48, 72, [l(.08, L.syrup, false, 'rc_l_vanilla'), l(.38, L.milk, true, 'rc_l_oat'), l(.16, L.coffee), l(.24, L.gelato, false, 'rc_l_cheesecake')], false);
    case 'cr_vietnamese_iced': return g('tumbler', 48, 70, [l(.14, L.condensed, false, 'rc_l_condensed'), l(.62, L.coldBrew, true)], false);
    case 'cr_salted_caramel_cold': return top(g('tumbler', 48, 72, [l(.06, L.syrup, false, 'rc_l_caramel'), l(.52, L.filter, true), l(.24, L.foam)], false), 'drizzle');
    case 'cr_pumpkin_cream': return top(g('tumbler', 48, 72, [l(.06, L.syrup, false, 'rc_l_vanilla'), l(.52, L.coldBrew, true), l(.24, L.pumpkin, false, 'rc_l_pumpkin')], false), 'cinnamon');
    case 'cr_vanilla_sweet_cold_brew': return g('tumbler', 48, 72, [l(.06, L.syrup, false, 'rc_l_vanilla'), l(.52, L.coldBrew, true), l(.24, L.foam)], false);
    case 'cr_lavender_oat': return g('tall', 46, 72, [l(.08, L.lavender, false, 'rc_l_lavender'), l(.18, L.coffee), l(.50, L.milk, false, 'rc_l_oat'), l(.10, L.foam)]);
    case 'cr_cinnamon_dolce': return top(g('tall', 46, 72, [l(.08, L.syrup, false, 'rc_l_cinnamon'), l(.18, L.coffee), l(.48, L.milk), l(.12, L.foam)]), 'cinnamon');
    case 'cr_iced_mocha': return g('tumbler', 48, 70, [l(.14, L.cocoa, false, 'rc_l_chocolate'), l(.20, L.coffee), l(.46, L.milk, true)], false);
    case 'cr_flat_white_cafe': return g('cup', 60, 46, [l(.34, L.coffee), l(.36, L.milk), l(.08, L.foam)]);
    case 'cr_irish_cream': return g('mug', 52, 60, [l(.10, L.condensed, false, 'rc_l_irish'), l(.18, L.coffee), l(.44, L.milk), l(.12, L.foam)]);
    default: return g('tall', 46, 70, [l(.28, L.coffee), l(.48, L.milk), l(.10, L.foam)]);
  }
}

/**
 * The glass of one of the owner's drinks, from its parts (myGlass in Vetrina.kt): the vessel from ice and milk, each
 * band's height from its volume (coffee from the machine's preset, the milk typed, a splash for what goes in the cup).
 */
export function myGlass(m: MyDrink): GlassSpec {
  const base = drinkById(m.base);
  const coffeeMl = base?.outputMl ? Object.values(base.outputMl)[0] : 40;
  const foamShare = ({ steamed: .10, thin: .22, thick: .36, extra_thick: .50, cold_foam: .45 } as Record<string, number>)[m.froth ?? ''] ?? 0;
  const kinds = myLayers(m);
  const vol = kinds.map((k) => (k === 'CUP' ? 14 : k === 'COFFEE' ? coffeeMl : k === 'MILK' ? m.milk * (1 - foamShare) : m.milk * foamShare * 1.6));
  const total = Math.max(1, vol.reduce((a, b) => a + b, 0));
  const americano = base?.kind === 'americano';
  const ls = kinds.map((k, i) => {
    const f = Math.max(.07, (vol[i] / total) * .80);
    return k === 'CUP' ? l(f, L.syrup) : k === 'COFFEE' ? l(f, americano ? L.americano : L.coffee, m.ice && !hasMilk(m))
      : k === 'MILK' ? l(f, L.milk, m.ice) : l(f, L.foam);
  });
  // Cold milk poured as it is cools the drink: no steam, as with ice or cold foam.
  const hot = !m.ice && m.froth !== 'cold_foam' && !(hasMilk(m) && m.froth == null);
  const TOP: Record<string, Topping> = { WHIPPED_CREAM: 'cream', CARAMEL_DRIZZLE: 'drizzle', COCOA: 'cocoa', CINNAMON: 'cinnamon', CHOCOLATE_SHAVINGS: 'shavings', PISTACHIOS: 'nuts' };
  const toppings = m.top.map((e) => TOP[e.k]).filter(Boolean);
  const out = m.ice ? g('tumbler', 48, 70, ls, false) : m.milk >= 150 ? g('tall', 46, 74, ls, hot) : hasMilk(m) ? g('cup', 62, 50, ls, hot)
    : americano ? g('mug', 50, 60, ls) : g('cup', 56, 42, ls);
  return { ...out, toppings };
}

/** Single, double, quad: a cup a quarter smaller or bigger, so the two are told apart before the name is read. */
const SIZE: Record<string, number> = { single: .77, double: 1, luxe: 1.22 };

/** What a drink looks like: its layers, in the cup its owner picked for it. */
export function glassOf(d: Drink): GlassSpec {
  const cup = cupOf(d.id), size = /^(espresso|americano|cold_pressed)$/.test(d.kind) && !d.mine ? SIZE[d.basket ?? ''] : undefined;
  return { ...plainGlass(d), cup, size };
}

function plainGlass(d: Drink): GlassSpec {
  if (d.mine) return myGlass(d.mine);
  const dose = d.doseG ?? 0;
  switch (d.kind) {
    case 'espresso': {
      const fill = d.id.startsWith('ristretto_') ? -0.1 : d.id.startsWith('lungo_') ? 0.1 : 0;
      if (dose <= 9) return g('cup', 54, 40, [l(.42 + fill, L.coffee), l(.16, L.crema)]);
      if (dose <= 18) return g('cup', 60, 44, [l(.52 + fill, L.coffee), l(.16, L.crema)]);
      return g('cup', 68, 48, [l(.62 + fill, L.coffee), l(.16, L.crema)]);
    }
    case 'americano':
      if (d.basket === 'single') return g('mug', 42, 52, [l(.68, L.americano), l(.08, L.crema)]);
      if (d.basket === 'double') return g('mug', 46, 56, [l(.72, L.americano), l(.08, L.crema)]);
      return g('mug', 52, 60, [l(.78, L.americano), l(.08, L.crema)]);
    case 'cold_pressed':
      return g('tumbler', dose <= 18 ? 44 : 50, dose <= 18 ? 56 : 62, [l(.56, L.coffee, true), l(.12, L.crema)], false);
    case 'filter':
      return d.tempControl ? g('mug', 50, 60, [l(.80, L.filter)]) : g('tumbler', 48, 64, [l(.74, L.coldBrew, true)], false);
    case 'hot_water': return g('mug', 50, 60, [l(.78, L.water)]);
    case 'froth':
      switch (d.id) {
        case 'froth_steamed': return g('tall', 46, 66, [l(.70, L.milk), l(.08, L.foam)]);
        case 'froth_thin': return g('tall', 46, 66, [l(.58, L.milk), l(.20, L.foam)]);
        case 'froth_extra_thick': return g('tall', 46, 66, [l(.30, L.milk), l(.50, L.foam)]);
        case 'froth_cold': return g('tall', 46, 66, [l(.44, L.milk), l(.36, L.foam)], false);
        default: return g('tall', 46, 66, [l(.44, L.milk), l(.36, L.foam)]);
      }
  }
  return recipeGlass(d.id);
}

export { DrinkGlass } from './glassart';
