// First screen: the machine, with your usual under its spouts. A recent one tapped takes its place; Start makes it.
import { useMemo, useRef, useState } from 'preact/hooks';
import { t, num } from '../i18n';
import { M, drinkById, drinkName, type Drink, type Profile } from '../machine';
import { DrinkGlass, glassOf } from '../glass';
import { activeBean, beanDay, get, mineKey, num0, picks, recKey, useStore } from '../store';
import { Icon, useDock } from '../ui';
import { greeting, outOf, type Go } from '../nav';
import { baseMilk } from '../steps';
import { guideBase } from '../guidesteps';
import { allDrinks } from '../pantry';
import { myDrinks, toDrink } from '../mine';
import { hasFresh } from '../linked';
import { InstallChip } from './install';
import { flight } from '../cupchoice';
import { CupSpot } from './cupspot';
import { useDark } from '../theme';
import { BrewScene, homeSpot } from './brewscene';
import { Thing } from './things';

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

/** A kind's tile shows one or two of its drinks; the last one, every drink. */
const KINDS: [string, string[]][] = [
  ['espresso', ['espresso_double', 'americano_double']], ['hot_milk', ['recipe_cappuccino', 'recipe_latte']], ['iced', ['filter_cold_brew', 'filter_over_ice']],
  ['sweet', ['cr_mocha']], ['filter', ['filter_classic']], ['froth', ['froth_thick']], ['menu', ['cr_caramel_macchiato', 'cr_matcha_iced']],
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
  const [id, setId] = useState(flight.back ? flight.id : row[0]?.id);
  const d = row.find((x) => x.id === id) ?? row[0] ?? drinkById(p.drinks[0])!;
  const bean = activeBean();
  const all = allDrinks(p);
  const kinds = KINDS.map(([c, ids]) => ({ c, ids, n: c === 'menu' ? all.length : all.filter((x) => x.menuKind === c).length })).filter((k) => k.n);
  // Room for the longest name of the row, so the picture stands still from cup to cup.
  const long = row.some((x) => drinkName(x).length > 18);
  const main = useRef<HTMLElement>(null), dark = useDark();
  // Back from the cups: the cup lands full, it does not pour again.
  const [landed] = useState(() => { const b = flight.back; flight.back = false; return b ? flight.id : null; });
  const place = () => { const b = main.current!.querySelector('.brewscene')!.getBoundingClientRect(), s = homeSpot(dock, long)(b.width, b.height); return { x: b.left + s.x, y: b.top + s.y, unit: s.unit }; };
  const openCup = () => { flight.from = place(); flight.id = d.id; go({ name: 'cup', id: d.id }); };
  const spot = useMemo(() => homeSpot(dock, long), [dock, long]), [nudge, setNudge] = useState(false);
  return (
    <main class={`home2 ${long ? 'long' : ''}`} ref={main}>
      <BrewScene d={d} dark={dark} spot={spot} full={landed === d.id} nudge={nudge} />
      <div class="h2-words">
        <p class="h2-hi"><span>{greeting()}</span>{bean ? <button onClick={() => go({ name: 'beans' })}><Icon name="Bean" size={15} /><span>{bean.name}</span></button> : null}<InstallChip where="top" /></p>
        <h1 class="h h2-name swap" key={d.id}>{drinkName(d)}</h1>
        <dl class="h2-facts swap" key={`${d.id}f`}>{facts(d, p).map(([k, v]) => <div><dt>{t(k)}</dt><dd>{v}</dd></div>)}</dl>
        <button class="steel-btn big" data-tip="start" onClick={() => go({ name: 'guide', id: d.id })}><Icon name="Play" size={18} />{t('h2_start')}</button>
      </div>
      <CupSpot key={d.id} d={d} box={main} spot={spot} open={openCup} onNudge={setNudge} />
      <div class={`h2-row ${dock ? 'lay' : ''}`} role="group" aria-label={t('h2_yours')}>
        {row.map((x) => (
          <button class={`h2-pick ${x.id === d.id ? 'on' : ''}`} key={x.id} aria-pressed={x.id === d.id} onClick={() => setId(x.id)}>
            <DrinkGlass spec={glassOf(x)} scale={dock ? .72 : .82} max={dock ? 82 : 78} />
            <span class={drinkName(x).length > 16 ? 'long' : ''}>{drinkName(x)}</span>
          </button>
        ))}
      </div>
      {dock ? <button class="h2-all" data-tip="kitchen" onClick={() => go({ name: 'home', cat: 'menu' })}><b>{all.length}</b><span>{t('h2_all')}</span>{hasFresh() ? <i class="news" /> : null}</button> : null}
      {!dock ? (
        <section class="h2-more">
          <h2 class="h head">{t('h2_find')}</h2>
          <div class="h2-kinds">
            <button class="k-tile" data-tip="kitchen" onClick={() => go({ name: 'home', cat: 'kitchen' })}><span class="kn">{t('inv_title')}<small>{t('kit_tile')}</small></span><span class="k-pics">{['oat', 'vanilla', 'chocolate', 'matcha'].map((x) => <Thing key={x} id={x} h={76} />)}</span></button>
            {kinds.map(({ c, ids, n }) => (
              <button onClick={() => go({ name: 'home', cat: c })}>
                <span class="kg">{ids.filter((x) => p.drinks.includes(x)).slice(0, c === 'iced' ? 1 : 2).map((x) => <DrinkGlass spec={glassOf(drinkById(x)!)} scale={1} max={c === 'iced' ? 96 : 72} />)}</span>
                <span class="kn">{t(c === 'menu' ? 'h2_all' : M.menuKinds[c])}</span>
                {c === 'menu' && hasFresh() ? <i class="news" /> : <span class="kc">{n}</span>}
              </button>
            ))}
            <button class="own" onClick={() => go({ name: 'mine' })}><span class="kg"><Icon name="Plus" size={26} /></span><span class="kn">{t('h2_own')}</span></button>
          </div>
          <button class="glass can-bar" onClick={() => go({ name: 'can' })}><Icon name="Book" size={20} /><span class="grow">{t('can_title')}</span><Icon name="Chevron" size={18} /></button>
          <InstallChip where="bar" />
        </section>
      ) : null}
    </main>
  );
}
