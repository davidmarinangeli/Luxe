// Home "Counter" (MainScreen on the phone): greeting, your usual five, Explore; a category opens as a chip bar + tiles.
import { InstallChip } from './install';
import { t, num } from '../i18n';
import { M, drinksIn, type Drink, type Profile, drinkName } from '../machine';
import { baseMilk } from '../steps';
import { DrinkGlass, glassOf } from '../glass';
import { get, picks, useStore, type Pick } from '../store';
import { useEffect, useRef, useState } from 'preact/hooks';
import { BackButton, Chip, Icon, Lab, useDock, type IconName } from '../ui';
import { have, menuDrinks, missing, showAll } from '../pantry';
import { hasFresh } from '../linked';
import { Home2 } from './home2';
import { Menu } from './menu';
import { basketShort, daysAgo, glyph, greeting, hm, outOf, type Go } from '../nav';
import { BeanChip } from './beans';

/** "9 g → 22.5 ml", "108 ml · •••", "double · 150 ml milk": reflects saved strength & output ml. */
export function Spec({ d }: { d: Drink }) {
  const str = Number(get(`strength.${d.id}`) ?? d.defaultStrength);
  const out = outOf(d, str);
  const showDots = str !== d.defaultStrength && (d.kind === 'espresso' || d.kind === 'americano');
  const dots = showDots ? <> · <em>{glyph(str)}</em></> : null;
  if (d.doseG && out) return <>{num(d.doseG)} g → <em>{num(out)} ml</em>{dots}</>;
  if (out) return <><em>{num(out)} ml</em>{d.kind === 'americano' ? ` · ${basketShort(d).toLowerCase()}` : ''}{dots}</>;
  if (d.doseG && showDots) return <>{num(d.doseG)} g{dots}</>;
  const milk = baseMilk(d);
  const base = d.recipe?.base ?? d.community?.base;
  const word = base?.includes('single') ? t('basket_single_short').toLowerCase() : base?.includes('double') ? t('basket_double_short').toLowerCase() : '';
  if (milk) return <>{word ? `${word} · ` : ''}<em>{t('rc_chip_milk', milk)}</em></>;
  if (d.community?.tag) return <>{t(d.community.tag)}</>;
  if (d.froth) return <>{t(M.froths[d.froth])}</>;
  return <>{basketShort(d)}</>;
}

export function DrinkTile({ d, onClick, meta, i = 0, hero, scale }: { d: Drink; onClick: () => void; meta?: string; i?: number; hero?: boolean; scale?: number }) {
  return (
    <button class={`glass tile ${hero ? 'hero' : ''}`} style={{ animationDelay: `${i * 40}ms` }} onClick={onClick}>
      <span class="tile-glass"><DrinkGlass spec={glassOf(d)} scale={scale ?? (hero ? 1.25 : 1)} /></span>
      <span class="tile-text">
        <span class="h name">{drinkName(d)}</span>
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

export function openDrink(d: Drink, go: Go) {
  go({ name: 'guide', id: d.id });
}

export function Home({ p, cat, go, top }: { p: Profile; cat?: string; go: Go; top: preact.ComponentChildren }) {
  useStore();
  const h = have();
  const menu = menuDrinks(p).filter((d) => showAll() || !missing(d, h).length);
  if (!cat) return <Home2 p={p} go={go} />;
  if (!cat) {
    const usual = picks(p);
    return (
      <main class="page home">
        <header class="top">
          <h1 class="h title">{greeting()}</h1>
          <BeanChip go={go} />
          {top}
        </header>
        <InstallChip where="bar" />
        <Lab>{t('usual_head')}</Lab>
        <div class="usual">
          {usual.map((u, i) => <DrinkTile d={u.drink} i={i} hero={i === 0} meta={usualMeta(u)} onClick={() => openDrink(u.drink, go)} />)}
        </div>
        <Lab>{t('explore')}</Lab>
        <div class="explore">
          {EXPLORE.filter(([c]) => drinksIn(c, p).length).map(([c, ic]) => (
            <button class="glass explore-chip" onClick={() => go({ name: 'home', cat: c })}><Icon name={ic} size={20} /><span>{t(M.categories[c])}</span></button>
          ))}
          <button class="glass explore-chip" onClick={() => go({ name: 'home', cat: 'menu' })}><Icon name="Book" size={20} /><span>{t('menu_count_chip', menu.length)}</span>{hasFresh() ? <i class="news" /> : null}</button>
        </div>
      </main>
    );
  }
  // Back to Home sits apart from the chips, top left like every other screen (David: it was lost among them).
  const chips = (
    <div class="cat-head">
    <BackButton label={t('usual')} onClick={() => go({ name: 'home' }, true)} />
    <nav class="cats">
      {EXPLORE.filter(([c]) => drinksIn(c, p).length).map(([c, ic]) => (
        <Chip label={t(M.categories[c])} icon={ic} on={cat === c} onClick={() => go({ name: 'home', cat: c }, true)} />
      ))}
      <Chip label={t('menu_home')} icon="Book" news={hasFresh()} count={menu.length} on={cat === 'menu'} onClick={() => go({ name: 'home', cat: 'menu' }, true)} />
    </nav>
    </div>
  );
  if (cat === 'menu') return <Menu p={p} go={go} chips={chips} />;
  const list = drinksIn(cat, p);
  return (
    <main class="page home-cat">
      {chips}
      <Columns items={list} go={go} />
    </main>
  );
}

/**
 * Tiles in columns of two that scroll sideways on the dock (3.4 columns in view, both edges fade while there is more),
 * a two-wide grid on a portrait phone.
 */
export function Columns({ items, go }: { items: Drink[]; go: Go }) {
  const ref = useRef<HTMLDivElement>(null);
  const dock = useDock();
  const [edges, setEdges] = useState({ back: false, more: false });
  const [h, setH] = useState(0);
  // One scale for every glass of the row, from the tallest (fitOneLine / scale in CommunityRow on the phone).
  const tallest = Math.max(1, ...items.map((d) => glassOf(d).h));
  const stage = (h - 12) / 2 - 26 - 41 - 12;
  const scale = dock && h ? Math.min(1.25, Math.max(.25, (stage - 6) / (tallest * 1.25))) : 1;
  // Scrolling fires many events a frame: measure once per frame, and re-render only when an edge changes.
  const frame = useRef(0);
  const measure = () => {
    frame.current = 0;
    const el = ref.current;
    if (!el) return;
    const back = el.scrollLeft > 2, more = el.scrollLeft + el.clientWidth < el.scrollWidth - 2;
    setEdges((e) => (e.back === back && e.more === more ? e : { back, more }));
  };
  const sync = () => { frame.current ||= requestAnimationFrame(measure); };
  useEffect(() => {
    const el = ref.current;
    if (!el) return;
    const ro = new ResizeObserver(() => { setH(el.clientHeight); sync(); });
    ro.observe(el);
    return () => { ro.disconnect(); cancelAnimationFrame(frame.current); frame.current = 0; };
  }, [dock]);
  const cols: Drink[][] = [];
  for (let k = 0; k < items.length; k += 2) cols.push(items.slice(k, k + 2));
  return (
    <div ref={ref} class={`hrow ${edges.back ? 'back' : ''} ${edges.more ? 'more' : ''}`} onScroll={sync}>
      {cols.map((col, ci) => (
        <div class="hcol">
          {col.map((d, k) => <DrinkTile d={d} i={ci * 2 + k} scale={scale} onClick={() => openDrink(d, go)} />)}
          {col.length === 1 ? <span class="hspacer" /> : null}
        </div>
      ))}
    </div>
  );
}
