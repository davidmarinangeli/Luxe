// SVG port of Vetrina.kt's DrinkGlass / StagedGlass and glassOf / recipeGlass: same vessels, sizes and layers.
import type { Drink } from './machine';

const L = {
  coffee: '#3E2416', crema: '#C98A4B', americano: '#6A4129', filter: '#4A3220', coldBrew: '#2E1E14', milk: '#E6D8C2',
  foam: '#F7F2EA', matcha: '#8DB36B', ice: 'rgba(185,198,206,.55)', water: 'rgba(185,211,224,.55)', cocoa: '#5A3424',
  syrup: '#9A6638', tea: '#8A4E24', chai: '#B07A4C', condensed: '#EBDDBF', gelato: '#F3E9D2',
};
type Vessel = 'cup' | 'mug' | 'tall' | 'tumbler';
export interface Layer { f: number; color: string; ice?: boolean; label?: string }
export interface GlassSpec { vessel: Vessel; w: number; h: number; layers: Layer[]; hot: boolean }
const g = (vessel: Vessel, w: number, h: number, layers: Layer[], hot = true): GlassSpec => ({ vessel, w, h, layers, hot });
const l = (f: number, color: string, ice = false, label?: string): Layer => ({ f, color, ice, label });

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
    default: return g('tall', 46, 70, [l(.28, L.coffee), l(.48, L.milk), l(.10, L.foam)]);
  }
}

export function glassOf(d: Drink): GlassSpec {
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

const radius = (s: GlassSpec) => s.w * ({ cup: .40, mug: .26, tall: .22, tumbler: .14 }[s.vessel]);
const taper = (s: GlassSpec) => ({ tall: .12, tumbler: .08, cup: 0, mug: 0 }[s.vessel]);
const hasHandle = (s: GlassSpec) => s.vessel === 'cup' || s.vessel === 'mug';
let uid = 0;

/**
 * A lit glass with its layers, pouring in once; hot drinks steam; an amber glow on the floor.
 * [fills] (0..1 per layer) makes it the recipe's staged glass: what is still to pour is a faint block, [glowAt] glows.
 */
export function DrinkGlass({ spec, scale = 1, fills, glowAt = -1, pour = true, steam }: { spec: GlassSpec; scale?: number; fills?: number[]; glowAt?: number; pour?: boolean; steam?: boolean }) {
  const id = `g${uid++}`;
  const { w, h } = spec;
  const r = radius(spec);
  const ins = (w * taper(spec)) / 2;
  const handle = hasHandle(spec);
  const outerW = handle ? w * 1.26 : w;
  const pad = 22; // room for steam above and glow below
  const body = `M0 0 L${ins} ${h - r} Q${ins} ${h} ${ins + r} ${h} L${w - ins - r} ${h} Q${w - ins} ${h} ${w - ins} ${h - r} L${w} 0 Z`;
  const rim = `M0 0 L${ins} ${h - r} Q${ins} ${h} ${ins + r} ${h} L${w - ins - r} ${h} Q${w - ins} ${h} ${w - ins} ${h - r} L${w} 0`;
  let y = h;
  const bands: preact.JSX.Element[] = [];
  const pending: preact.JSX.Element[] = [];
  spec.layers.forEach((ly, i) => {
    const part = ly.f * (fills ? Math.max(0, Math.min(1, fills[i])) : 1);
    const lh = h * part;
    if (lh > 0) {
      bands.push(<rect key={`b${i}`} x={0} y={y - lh} width={w} height={lh} fill={ly.color} class={pour && !fills ? 'pour' : 'fill'} style={{ animationDelay: `${i * 0.35}s` }} />);
      if (ly.ice) for (let k = 0; k < Math.min(4, Math.floor(lh / 9)); k++) {
        bands.push(<rect key={`i${i}${k}`} x={w * (k % 2 ? .52 : .2)} y={y - lh + 3 + k * 9} width={w * .26} height={7} rx={1.5} fill="rgba(255,255,255,.28)" stroke="rgba(255,255,255,.45)" stroke-width={.6} />);
      }
      y -= lh;
    }
  });
  if (fills) {
    let dy = y;
    spec.layers.forEach((ly, i) => {
      const left = ly.f * (1 - Math.max(0, Math.min(1, fills[i])));
      if (left * h < 2) return;
      const lh = h * left;
      pending.push(<rect key={`p${i}`} x={0} y={dy - lh} width={w} height={lh} fill="var(--mute)" opacity={i === glowAt ? undefined : .1} class={i === glowAt ? 'breathe-fill' : ''} />);
      pending.push(<line key={`pl${i}`} x1={0} x2={w} y1={dy - lh} y2={dy - lh} stroke="var(--mute)" stroke-opacity={.25} stroke-width={.6} />);
      dy -= lh;
    });
  }
  const hot = steam ?? spec.hot;
  return (
    <svg class="glass-svg" width={outerW * scale} height={(h + pad * 1.6) * scale} viewBox={`0 ${-pad} ${outerW} ${h + pad * 1.6}`} aria-hidden="true">
      <defs>
        <clipPath id={`${id}c`}><path d={body} /></clipPath>
        <linearGradient id={`${id}v`} x1="0" x2="1"><stop offset="0" stop-color="#000" stop-opacity=".22" /><stop offset=".28" stop-opacity="0" /><stop offset=".72" stop-opacity="0" /><stop offset="1" stop-color="#000" stop-opacity=".26" /></linearGradient>
        <linearGradient id={`${id}h`} x1="0" x2="0" y1="0" y2="1"><stop offset="0" stop-color="#fff" stop-opacity=".45" /><stop offset="1" stop-color="#fff" stop-opacity="0" /></linearGradient>
        <radialGradient id={`${id}f`}><stop offset="0" stop-color="#E8B26A" stop-opacity=".5" /><stop offset=".5" stop-color="#E8B26A" stop-opacity=".18" /><stop offset="1" stop-color="#E8B26A" stop-opacity="0" /></radialGradient>
      </defs>
      <ellipse cx={w / 2} cy={h + 1} rx={w * .95} ry={9} fill={`url(#${id}f)`} />
      <g clip-path={`url(#${id}c)`}>
        <rect x={0} y={0} width={w} height={h} fill="rgba(255,255,255,.05)" />
        {bands}
        {pending}
        {y < h ? <line x1={0} x2={w} y1={y + .75} y2={y + .75} stroke="rgba(255,255,255,.35)" stroke-width={1.2} /> : null}
        <rect x={0} y={0} width={w} height={h} fill={`url(#${id}v)`} />
        <rect x={w * .16} y={h * .08} width={4.5} height={h * .78} rx={3} fill={`url(#${id}h)`} />
      </g>
      <path d={rim} fill="none" stroke="var(--edge)" stroke-width={2} stroke-linejoin="round" />
      {handle ? <path d={`M${w - 1} ${h * .22} C${w + w * .3} ${h * .18} ${w + w * .3} ${h * .72} ${w - ins - 2} ${h * .74}`} fill="none" stroke="var(--edge)" stroke-width={2.4} stroke-linecap="round" /> : null}
      {hot && (!fills || fills.some((f) => f > 0)) ? (
        <g class="steam">
          <path d={`M${w * .38} -2 q -5 -9 0 -16 q 5 -7 0 -16`} />
          <path d={`M${w * .6} -2 q 5 -9 0 -16 q -5 -7 0 -16`} />
        </g>
      ) : null}
    </svg>
  );
}
