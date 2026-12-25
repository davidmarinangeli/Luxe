// First screen: the machine, with your usual under its spouts. A recent one tapped takes its place; Start makes it.
import { useState } from 'preact/hooks';
import { drinkName, drinksIn, type Drink, type Profile } from '../machine';
import { DrinkGlass, glassOf } from '../glass';
import { get, num0, activeBean, beanDay, mineKey, recKey, picks, useStore } from '../store';
import { Icon, useDock } from '../ui';
import { outOf, greeting, type Go } from '../nav';
import { espressoBase, baseMilk } from '../steps';
import { num } from '../i18n';
import { menuDrinks } from '../pantry';
import { myDrinks, toDrink } from '../mine';
import { Stage } from './stage';

/** What matters before you start, in words: grind, coffee in, coffee out, milk. */
export function facts(d: Drink, p: Profile): [string, string][] {
  const b = d.kind === 'recipe' || d.mine ? espressoBase(d) : d;
  const out: [string, string][] = [];
  if (b && (b.kind === 'espresso' || b.kind === 'americano' || b.kind === 'cold_pressed')) {
    out.push(['Grind', String(num0(mineKey(b.id, undefined, p.grindMax)) ?? num0(recKey(b.id, undefined, p.grindMax)) ?? p.grindDefault)]);
    if (b.doseG) out.push(['Coffee', `${num(b.doseG)} g`]);
    const ml = outOf(b, Number(get(`strength.${b.id}`) ?? b.defaultStrength));
    if (ml) out.push(['In the cup', `${num(ml)} ml`]);
  }
  const m = baseMilk(d) ?? d.mine?.milk;
  if (m) out.push(['Milk', `${num(m)} ml`]);
  return out;
}

export function Home2({ p, go }: { p: Profile; go: Go }) {
  useStore();
  const dock = useDock();
  const mine = myDrinks().slice(0, 1).map(toDrink);
  const usual = picks(p).map((x) => x.drink);
  // Usual, what you made last, and one of your own.
  const row = [...usual.filter((x) => x.kind !== 'froth').slice(0, 3), ...mine].filter((d, i, a) => a.findIndex((x) => x.id === d.id) === i).slice(0, 5);
  const [id, setId] = useState(row[0]?.id);
  const d = row.find((x) => x.id === id) ?? row[0];
  const bean = activeBean();
  const total = ['espresso', 'cold', 'coffee', 'milk'].reduce((a, c) => a + drinksIn(c, p).length, 0) + menuDrinks(p).length;
  const more: [string, string, string[]][] = [
    ['espresso', 'Espresso', ['espresso_double', 'americano_double']], ['cold', 'Cold', ['filter_cold_brew']],
    ['coffee', 'Filter', ['filter_classic']], ['milk', 'Milk', ['froth_thick']], ['menu', 'Recipes', ['cr_caramel_macchiato', 'cr_matcha_iced']],
  ];
  return (
    <main class="home2">
      <Stage d={d} key={d.id} />
      <div class="h2-words">
        <p class="h2-hi">{greeting()}{bean ? <button onClick={() => go({ name: 'beans' })}><Icon name="Bean" size={15} />{bean.name.replace(' 100% Arabica', '')}{beanDay(bean) != null ? `, day ${beanDay(bean)}` : ''}</button> : null}</p>
        <h1 class="h h2-name">{drinkName(d)}</h1>
        <dl class="h2-facts">{facts(d, p).map(([k, v]) => <div><dt>{k}</dt><dd>{v}</dd></div>)}</dl>
        <button class="steel-btn big" onClick={() => go({ name: 'guide', id: d.id })}><Icon name="Play" size={18} />Start</button>
      </div>
      <div class="h2-row" role="group" aria-label="Your drinks">
        {row.map((x, i) => (
          <button class={`h2-pick ${x.id === d.id ? 'on' : ''}`} aria-pressed={x.id === d.id} onClick={() => setId(x.id)}>
            <DrinkGlass spec={glassOf(x)} scale={dock ? .74 : .8} pour={false} steam={false} />
            <span>{i === 0 ? 'Usual' : x.mine ? x.mine.name : drinkName(x)}</span>
          </button>
        ))}
        {dock ? <button class="h2-all" onClick={() => go({ name: 'home', cat: 'menu' })}><b>{total}</b><span>All drinks</span></button> : null}
      </div>
      {!dock ? (
        <section class="h2-more">
          <h2 class="h head">Find another drink</h2>
          <div class="h2-kinds">
            {more.map(([c, name, ids]) => (
              <button onClick={() => go({ name: 'home', cat: c })}>
                <span class="kg">{ids.map((i) => usualDrink(i)).filter(Boolean).map((x) => <DrinkGlass spec={glassOf(x!)} scale={.95} pour={false} steam={false} />)}</span>
                <span class="kn">{name}</span><span class="kc">{c === 'menu' ? menuDrinks(p).length : drinksIn(c, p).length}</span>
              </button>
            ))}
            <button class="own" onClick={() => go({ name: 'mine' })}><span class="kg"><Icon name="Plus" size={26} /></span><span class="kn">Make your own</span></button>
          </div>
        </section>
      ) : null}
    </main>
  );
}
import { drinkById } from '../machine';
const usualDrink = (id: string) => drinkById(id);
