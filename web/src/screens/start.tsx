// First screen: the machine, with your usual under its spouts. A recent one tapped takes its place; Start makes it.
import { useState } from 'preact/hooks';
import { t, num } from '../i18n';
import { M, drinkById, drinkName, drinksIn, type Drink, type Profile } from '../machine';
import { DrinkGlass, glassOf } from '../glass';
import { activeBean, beanDay, get, mineKey, num0, picks, recKey, useStore } from '../store';
import { Icon, useDock } from '../ui';
import { greeting, outOf, type Go } from '../nav';
import { baseMilk } from '../steps';
import { guideBase } from '../guidesteps';
import { menuDrinks } from '../pantry';
import { myDrinks, toDrink } from '../mine';
import { hasFresh } from '../linked';
import { InstallChip } from './install';
import { useDark } from '../theme';
import { BrewScene, homeSpot } from './brewscene';

/** What matters before you start, in words: grind, coffee in, coffee out, milk. */
export function facts(d: Drink, p: Profile): [string, string][] {
  const { base: b, single } = guideBase(d, p);
  const out: [string, string][] = [];
  if (b) {
    out.push(['fact_grind', String(num0(mineKey(b.id, undefined, p.grindMax)) ?? num0(recKey(b.id, undefined, p.grindMax)) ?? p.grindDefault)]);
    if (b.doseG) out.push(['fact_coffee', `${num(b.doseG)} g`]);
    const ml = outOf(b, Number(get(`strength.${b.id}`) ?? b.defaultStrength));
    if (ml) out.push(['fact_cup', `${num(ml)} ml`]);
  }
  const m = baseMilk(d) ?? d.mine?.milk;
  if (m) out.push(['fact_milk', `${num(single ? Math.round(m / 2) : m)} ml`]);
  return out;
}

/** A kind's tile shows one or two of its drinks. */
const KINDS: [string, string[]][] = [
  ['espresso', ['espresso_double', 'americano_double']], ['cold', ['filter_cold_brew', 'filter_over_ice']],
  ['coffee', ['filter_classic']], ['milk', ['froth_thick']], ['menu', ['cr_caramel_macchiato', 'cr_matcha_iced', 'recipe_latte']],
];

/** Lying down the row goes on with these: a taste of every kind. */
const SHELF = ['recipe_cappuccino', 'recipe_latte', 'cr_caramel_macchiato', 'filter_cold_brew', 'cr_matcha_iced', 'cr_cortado', 'americano_double', 'recipe_cafe_au_lait', 'cr_brown_sugar', 'filter_classic', 'cr_mocha', 'recipe_hot_cocoa'];

export function Start({ p, go }: { p: Profile; go: Go }) {
  useStore();
  const dock = useDock();
  // Your usual, what you made last, and one of your own.
  // Lying down there is room for a shelf of them: after yours, some of every kind to try.
  const row = [...picks(p).map((x) => x.drink).filter((x) => x.kind !== 'froth').slice(0, dock ? 5 : 4), ...myDrinks().slice(0, dock ? 3 : 1).map(toDrink),
    ...(dock ? SHELF.filter((x) => p.drinks.includes(x)).map((x) => drinkById(x)!) : [])]
    .filter((d, i, a) => a.findIndex((x) => x.id === d.id) === i).slice(0, dock ? 14 : 5);
  const [id, setId] = useState(row[0]?.id);
  const d = row.find((x) => x.id === id) ?? row[0] ?? drinkById(p.drinks[0])!;
  const bean = activeBean(), day = bean ? beanDay(bean) : null;
  const kinds = KINDS.filter(([c]) => c === 'menu' || drinksIn(c, p).length);
  const total = kinds.reduce((a, [c]) => a + (c === 'menu' ? menuDrinks(p).length : drinksIn(c, p).length), 0);
  return (
    <main class="home2">
      <BrewScene d={d} dark={useDark()} spot={homeSpot(dock)} />
      <div class="h2-words">
        <p class="h2-hi"><span>{greeting()}</span>{bean ? <button onClick={() => go({ name: 'beans' })}><Icon name="Bean" size={15} /><span>{day != null ? t('h2_day', bean.name, day) : bean.name}</span></button> : null}<InstallChip where="top" /></p>
        <h1 class="h h2-name swap" key={d.id}>{drinkName(d)}</h1>
        <dl class="h2-facts swap" key={`${d.id}f`}>{facts(d, p).map(([k, v]) => <div><dt>{t(k)}</dt><dd>{v}</dd></div>)}</dl>
        <button class="steel-btn big" onClick={() => go({ name: 'guide', id: d.id })}><Icon name="Play" size={18} />{t('h2_start')}</button>
      </div>
      <div class={`h2-row ${dock ? 'lay' : ''}`} role="group" aria-label={t('h2_yours')}>
        {row.map((x, i) => (
          <button class={`h2-pick ${x.id === d.id ? 'on' : ''}`} key={x.id} aria-pressed={x.id === d.id} onClick={() => setId(x.id)}>
            <DrinkGlass spec={glassOf(x)} scale={dock ? .72 : .82} />
            <span>{i === 0 ? t('h2_usual') : drinkName(x)}</span>
          </button>
        ))}
      </div>
      {dock ? <button class="h2-all" onClick={() => go({ name: 'home', cat: 'menu' })}><b>{total}</b><span>{t('h2_all')}</span>{hasFresh() ? <i class="news" /> : null}</button> : null}
      {!dock ? (
        <section class="h2-more">
          <h2 class="h head">{t('h2_find')}</h2>
          <div class="h2-kinds">
            {kinds.map(([c, ids]) => (
              <button onClick={() => go({ name: 'home', cat: c })}>
                <span class="kg">{ids.filter((x) => p.drinks.includes(x)).slice(0, c === 'cold' ? 1 : 2).map((x) => <DrinkGlass spec={glassOf(drinkById(x)!)} scale={1} />)}</span>
                <span class="kn">{t(c === 'menu' ? 'cat_recipes' : M.categories[c])}</span>
                {c === 'menu' && hasFresh() ? <i class="news" /> : <span class="kc">{c === 'menu' ? menuDrinks(p).length : drinksIn(c, p).length}</span>}
              </button>
            ))}
            <button class="own" onClick={() => go({ name: 'mine' })}><span class="kg"><Icon name="Plus" size={26} /></span><span class="kn">{t('h2_own')}</span></button>
          </div>
          <InstallChip where="bar" />
        </section>
      ) : null}
    </main>
  );
}
