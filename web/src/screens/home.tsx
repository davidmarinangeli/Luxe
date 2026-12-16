// Home "Counter" (MainScreen on the phone): greeting, your usual five, Explore; a category opens as a chip bar + tiles.
import { t, num } from '../i18n';
import { M, drinksIn, hasBrewGuide, type Drink, type Profile } from '../machine';
import { baseMilk } from '../steps';
import { DrinkGlass, glassOf } from '../glass';
import { picks, type Pick } from '../store';
import { Chip, Icon, Lab, type IconName } from '../ui';
import { basketShort, daysAgo, greeting, hm, outOf, type Go } from '../nav';
import { BeanChip } from './beans';

/** "9 g → 22.5 ml", "double · 150 ml milk": the output in amber, like the tiles on the phone. */
export function Spec({ d }: { d: Drink }) {
  const out = outOf(d);
  if (d.doseG && out) return <>{num(d.doseG)} g → <em>{num(out)} ml</em></>;
  if (out) return <em>{num(out)} ml</em>;
  const milk = baseMilk(d);
  const base = d.recipe?.base ?? d.community?.base;
  const word = base?.includes('single') ? t('basket_single_short').toLowerCase() : base?.includes('double') ? t('basket_double_short').toLowerCase() : '';
  if (milk) return <>{word ? `${word} · ` : ''}<em>{t('rc_chip_milk', milk)}</em></>;
  if (d.community?.tag) return <>{t(d.community.tag)}</>;
  if (d.froth) return <>{t(M.froths[d.froth])}</>;
  return <>{basketShort(d)}</>;
}

export function DrinkTile({ d, onClick, meta, eyebrow, i = 0, hero }: { d: Drink; onClick: () => void; meta?: string; eyebrow?: string; i?: number; hero?: boolean }) {
  return (
    <button class={`glass tile ${hero ? 'hero' : ''}`} style={{ animationDelay: `${i * 40}ms` }} onClick={onClick}>
      {eyebrow ? <span class="lab tile-eyebrow">{eyebrow}</span> : null}
      <span class="tile-glass"><DrinkGlass spec={glassOf(d)} scale={hero ? 1.25 : 1} /></span>
      <span class="tile-text">
        <span class="h name">{t(d.name)}</span>
        <span class="spec"><Spec d={d} /></span>
        {meta ? <span class="caption meta">{meta}</span> : null}
      </span>
    </button>
  );
}

function usualMeta(p: Pick) {
  if (p.suggested || p.last == null) return t('usual_try');
  const n = daysAgo(p.last);
  return n === 0 ? t('usual_meta_today', p.count, hm(p.last)) : n === 1 ? t('usual_meta_yesterday', p.count) : t('usual_meta_days', p.count, n);
}

/** Explore row: the machine's own drinks by kind, then the Menu of composed drinks (recipes + community). */
const EXPLORE: [string, IconName][] = [['espresso', 'Espresso'], ['cold', 'Cold'], ['coffee', 'Filter'], ['milk', 'Milk']];
const menuOf = (p: Profile) => [...drinksIn('recipes', p), ...drinksIn('community', p)];

export function openDrink(d: Drink, go: Go) {
  go(hasBrewGuide(d) ? { name: 'brew', id: d.id } : { name: 'recipe', id: d.id });
}

export function Home({ p, cat, go, top }: { p: Profile; cat?: string; go: Go; top: preact.ComponentChildren }) {
  const menu = menuOf(p);
  if (!cat) {
    const usual = picks(p);
    return (
      <main class="page home">
        <header class="top">
          <h1 class="h title">{greeting()}</h1>
          <BeanChip go={go} />
          {top}
        </header>
        <Lab>{t('usual_head')}</Lab>
        <div class="usual">
          {usual.map((u, i) => <DrinkTile d={u.drink} i={i} hero={i === 0} meta={usualMeta(u)} onClick={() => openDrink(u.drink, go)} />)}
        </div>
        <Lab>{t('explore')}</Lab>
        <div class="explore">
          {EXPLORE.filter(([c]) => drinksIn(c, p).length).map(([c, ic]) => (
            <button class="glass explore-chip" onClick={() => go({ name: 'home', cat: c })}><Icon name={ic} size={20} /><span>{t(M.categories[c])}</span></button>
          ))}
          <button class="glass explore-chip" onClick={() => go({ name: 'home', cat: 'menu' })}><Icon name="Book" size={20} /><span>{t('menu_count_chip', menu.length)}</span></button>
        </div>
      </main>
    );
  }
  const list = cat === 'menu' ? menu : drinksIn(cat, p);
  const source = (d: Drink) => (d.category === 'community' ? t('cat_community') : t('rc_source_manual'));
  return (
    <main class="page">
      <nav class="cats">
        <Chip label={t('usual')} icon="Back" onClick={() => go({ name: 'home' }, true)} />
        {EXPLORE.filter(([c]) => drinksIn(c, p).length).map(([c, ic]) => (
          <Chip label={t(M.categories[c])} icon={ic} on={cat === c} onClick={() => go({ name: 'home', cat: c }, true)} />
        ))}
        <Chip label={t('menu_home')} icon="Book" count={menu.length} on={cat === 'menu'} onClick={() => go({ name: 'home', cat: 'menu' }, true)} />
      </nav>
      <div class="grid">
        {list.map((d, i) => <DrinkTile d={d} i={i} eyebrow={cat === 'menu' ? source(d) : undefined} onClick={() => openDrink(d, go)} />)}
      </div>
    </main>
  );
}
