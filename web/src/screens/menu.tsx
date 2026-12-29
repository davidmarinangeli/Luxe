// Every drink there is, on one page (DrinksScreen on the phone; owner, 2026-12-26): a search field, one row of kinds and one
// switch, "only with what I have at home". A recipe that misses something is dimmed, says what, and still opens. All of them
// are a list upright and a shelf of three rows lying down; a kind with few drinks fills the page with big tiles.
import type { ComponentChildren } from 'preact';
import { useEffect, useRef, useState } from 'preact/hooks';
import { t } from '../i18n';
import { M, drinkName, type Drink, type Ingredient, type Profile } from '../machine';
import { DrinkGlass, glassOf } from '../glass';
import { set, useStore } from '../store';
import { guestActive } from '../guest';
import { BackButton, Chip, Icon, OnOff, useDock, type IconName } from '../ui';
import { allDrinks, find, have, ingName, keepMenuMode, menuGroups, missing, needsText, showAll, tick, unlocks } from '../pantry';
import { fresh, hasFresh } from '../linked';
import type { Go } from '../nav';
import { baseMilk } from '../steps';
import { DrinkTile, Spec, openDrink } from './home';

type Cell = { d: Drink } | { act: 'new' | 'all' } | { act: 'unlock'; item: Ingredient; n: number };
/** What was searched stays while a drink is open, and goes with the page. */
let lastQuery = '';

export function Drinks({ p, cat, go }: { p: Profile; cat: string; go: Go }) {
  useStore();
  useEffect(keepMenuMode, []);
  const dock = useDock();
  const h = have();
  const all = allDrinks(p);
  const every = showAll();
  const shown = every ? all : all.filter((d) => !missing(d, h).length);
  const groups = menuGroups(shown, h);
  const kinds = groups.filter((g) => g.items.length);
  const kind = kinds.some((g) => g.kind === cat) ? cat : null;
  const [query, setQuery] = useState(lastQuery);
  const search = (q: string) => { lastQuery = q; setQuery(q); };
  const searching = !!query.trim();
  const news = fresh();

  const cells = (g: { kind: string; items: Drink[] }): Cell[] => [
    ...[...g.items].sort((a, b) => Number(!news[a.id]) - Number(!news[b.id])).map((d) => ({ d })), ...(g.kind === 'mine' ? [{ act: 'new' as const }] : []),
  ];
  // With the switch on, what one more thing would add, and the way to see the rest.
  const beyond = (of: Drink[]): Cell[] => every || of.every((d) => !missing(d, h).length) ? []
    : [...unlocks(of, h).slice(0, 2).map(([item, ds]) => ({ act: 'unlock' as const, item, n: ds.length })), { act: 'all' }];
  // A drink is found by its name or by what goes in it; the switch does not hide it, it only says what is missing.
  const sections: { kind?: string; list: Cell[] }[] = searching ? [{ list: find(all, query, drinkName).map((d) => ({ d })) }]
    : kind ? [{ list: [...cells(groups.find((g) => g.kind === kind)!), ...beyond(all.filter((d) => d.menuKind === kind))] }]
    : [...groups.map((g) => ({ kind: g.kind, list: cells(g) })), { list: beyond(all) }].filter((s) => s.list.length);
  const count = sections.reduce((n, s) => n + s.list.length, 0);
  const big = !!kind && !searching && count <= (dock ? 8 : 6);

  const act = (c: Exclude<Cell, { d: Drink }>) => ({
    new: { icon: 'Plus' as IconName, fill: true, title: t('my_new'), onClick: () => go({ name: 'mine' }) },
    all: { icon: 'Book' as IconName, title: t('menu_all_recipes'), onClick: () => set('menu.all', '1') },
    unlock: { count: 'n' in c ? c.n : 0, title: 'item' in c ? ingName(c.item) : '', sub: t('unlock_title'), onClick: () => go({ name: 'unlock' }) },
  })[c.act];
  /** Whose it is when it just came from another phone, else what the kitchen lacks for it. */
  const lineOf = (d: Drink) => news[d.id] ? t('link_from', news[d.id]) : needsText(missing(d, h)) && `+ ${needsText(missing(d, h))}`;

  const bigDrinks = big ? sections[0].list.flatMap((c) => ('d' in c ? [c.d] : [])) : [];

  const row = useRef<HTMLDivElement>(null);
  const chips = useRef<HTMLElement>(null);
  const bar = useRef<HTMLDivElement>(null);
  const [edges, setEdges] = useState({ back: false, more: false });
  const frame = useRef(0);
  // Measured once a frame, and rendered again only when an edge changes.
  const sync = () => {
    frame.current ||= requestAnimationFrame(() => {
      frame.current = 0;
      const el = row.current;
      if (!el) return;
      const back = el.scrollLeft > 2, more = el.scrollLeft + el.clientWidth < el.scrollWidth - 2;
      setEdges((e) => (e.back === back && e.more === more ? e : { back, more }));
    });
  };
  useEffect(() => {
    row.current?.scrollTo({ left: 0 });
    const ro = new ResizeObserver(sync);
    if (row.current) ro.observe(row.current);
    const page = row.current?.closest('.scr') ?? bar.current?.closest('.scr');
    const stick = () => bar.current?.classList.toggle('stuck', (page?.scrollTop ?? 0) > 6);
    page?.addEventListener('scroll', stick, { passive: true });
    return () => { page?.removeEventListener('scroll', stick); ro.disconnect(); cancelAnimationFrame(frame.current); frame.current = 0; };
  }, [dock, every, kind, query, big]);
  // The lit chip comes into view.
  useEffect(() => {
    const box = chips.current, on = box?.querySelector<HTMLElement>('.on');
    if (box && on) box.scrollTo({ left: on.offsetLeft - box.offsetLeft - 48, behavior: 'smooth' });
  }, [kind, searching]);
  const back = () => { if (searching) search(''); else { lastQuery = ''; go({ name: 'home' }, true); } };
  const to = (k: string) => { row.current?.closest('.scr')?.scrollTo(0, 0); go({ name: 'home', cat: k }, true); };

  const home = (
    <div class="find-home">
      <span onClick={() => set('menu.all', every ? '0' : '1')}>{t('find_home')}</span>
      <OnOff on={!every} label={t('find_home')} onChange={(on) => set('menu.all', on ? '0' : '1')} />
      <button class="round-ic glass menu-inv" aria-label={t('inv_edit')} onClick={() => go({ name: 'inventory' })}><Icon name="ShoppingList" size={20} /></button>
    </div>
  );
  return (
    <main class="page home-cat menu">
      <div class="find-bar" ref={bar}>
        <div class="find-top">
          <BackButton onClick={back} />
          <label class="find glass">
            <Icon name="Search" size={20} />
            <input type="search" enterkeyhint="search" autocomplete="off" value={query} maxLength={32} placeholder={t('find_hint')} aria-label={t('find_hint')}
              onInput={(e) => search(e.currentTarget.value)} onKeyDown={(e) => { if (e.key === 'Enter') e.currentTarget.blur(); }} />
            {query ? <button aria-label={t('find_clear')} onClick={() => search('')}><Icon name="Close" size={17} /></button> : null}
          </label>
          {!searching && dock ? home : null}
        </div>
        {!searching ? (
          <nav class="cats" ref={chips}>
            <Chip label={t('menu_all')} on={!kind} onClick={() => to('menu')} />
            {kinds.map((g) => <Chip key={g.kind} label={t(M.menuKinds[g.kind])} on={g.kind === kind} news={g.kind === 'mine' && hasFresh()} onClick={() => to(g.kind)} />)}
          </nav>
        ) : null}
      </div>
      {!searching && !dock ? home : null}
      {!count ? <p class="soft">{t('find_none')}</p> : big ? (
        <BigTiles key={kind} n={count} dock={dock} drinks={bigDrinks} lines={bigDrinks.map((d) => lineOf(d) || (baseMilk(d) ?? d.mine?.milk ? 'double · 180 ml milk' : ''))}>
          {(scale) => sections[0].list.map((c, i) => 'd' in c
            ? <DrinkTile key={c.d.id} d={c.d} i={i} scale={scale} line={lineOf(c.d)} onClick={() => openDrink(c.d, go)} />
            : <ActTile key={i} {...act(c)} />)}
        </BigTiles>
      ) : (
        <div ref={row} class={`menu-shelf ${edges.back ? 'back' : ''} ${edges.more ? 'more' : ''}`} onScroll={sync}>
          {sections.map((s, i) => (
            <Group key={s.kind ?? i} label={s.kind && t(M.menuKinds[s.kind])}>
              {s.list.map((c, k) => 'd' in c ? <DrinkCell key={c.d.id} d={c.d} line={lineOf(c.d)} dock={dock} onClick={() => openDrink(c.d, go)} /> : <ActCell key={k} {...act(c)} />)}
            </Group>
          ))}
        </div>
      )}
    </main>
  );
}

/**
 * The few drinks of one kind, as big as the page lets them be: two wide upright, one or two rows lying down. One size for
 * every cup, from the biggest; on two low rows the cup stands beside the words.
 */
function BigTiles({ n, dock, drinks, lines, children }: { n: number; dock: boolean; drinks: Drink[]; lines: string[]; children: (scale: number) => ComponentChildren }) {
  const ref = useRef<HTMLDivElement>(null);
  const [box, setBox] = useState({ w: 0, h: 0 });
  const rows = dock ? (n <= 4 ? 1 : 2) : Math.ceil(n / 2), across = dock ? Math.max(3, Math.ceil(n / rows)) : 2;
  useEffect(() => {
    const el = ref.current, page = el?.closest<HTMLElement>('.scr');
    if (!el || !page) return;
    const measure = () => {
      const foot = parseFloat(getComputedStyle(el.parentElement!).paddingBottom);
      setBox({ w: el.clientWidth, h: page.clientHeight - (el.getBoundingClientRect().top - page.getBoundingClientRect().top + page.scrollTop) - foot });
    };
    const ro = new ResizeObserver(measure);
    ro.observe(page); ro.observe(el);
    return () => ro.disconnect();
  }, [dock]);
  const names = drinks.map(drinkName);
  const beside = dock && rows === 2;
  const tileW = (box.w - 12 * (across - 1)) / across;
  const fair = (box.h - 12 * (rows - 1)) / rows;
  const tileH = Math.min(dock ? 340 : 300, Math.max(dock ? 90 : 206, fair));
  // Words that need a second line take it from the cup: the same for every tile of the page.
  const words = tileW - (beside ? tileW * .36 + 28 : 28), wraps = (text: string[], px: number) => text.some((x) => x.length * px > words) ? 20 : 0;
  const below = 92 + wraps(names, 9.8) + wraps(lines, 7.4);
  const tall = Math.max(1, ...drinks.map((d) => glassOf(d).h)), wide = Math.max(1, ...drinks.map((d) => glassOf(d).w));
  const scale = Math.max(.5, Math.min(2, (tileH - (beside ? 42 : below)) / (tall * 1.12), ((beside ? tileW * .36 : tileW) - (beside ? 8 : 44)) / wide));
  return (
    <div ref={ref} class={`big-tiles ${beside ? 'beside' : ''}`} style={{ gridTemplateColumns: `repeat(${across}, minmax(0, 1fr))`, gridAutoRows: `${Math.floor(tileH)}px`, visibility: box.w ? undefined : 'hidden' }}>
      {children(scale)}
    </div>
  );
}

function ActTile({ icon, count, fill, title, sub, onClick }: Act) {
  return (
    <button class="glass tile act" onClick={onClick}>
      <span class="tile-glass"><span class={`act-disc ${fill ? 'fill' : ''}`}>{icon ? <Icon name={icon} size={20} /> : `+${count}`}</span></span>
      <span class="tile-text"><span class="h name">{title}</span>{sub ? <span class="spec">{sub}</span> : null}</span>
    </button>
  );
}

function Group({ label, children }: { label?: string; children: ComponentChildren }) {
  return (
    <section class="menu-group">
      {label ? <h2 class="h">{label}</h2> : null}
      <div class="menu-cells">{children}</div>
    </section>
  );
}

function DrinkCell({ d, line, dock, onClick }: { d: Drink; line?: string | null; dock: boolean; onClick: () => void }) {
  const from = fresh()[d.id], name = drinkName(d);
  return (
    <button class={`glass menu-cell ${line && !from ? 'need' : ''}`} onClick={onClick}>
      {from ? <i class="news" /> : null}
      <span class="menu-glass"><DrinkGlass spec={glassOf(d)} scale={dock ? .6 : .66} max={dock ? 60 : 58} /></span>
      <span class="menu-text"><b class={`h ${name.length > 28 ? 'long' : ''}`}>{name}</b><span class={line && line.length > 30 ? 'long' : ''}>{line ?? <Spec d={d} />}</span></span>
    </button>
  );
}

/** A cell that does something else: a new drink, what one more item would add, every recipe. */
type Act = { icon?: IconName; count?: number; fill?: boolean; title: string; sub?: string; onClick: () => void };
function ActCell({ icon, count, fill, title, sub, onClick }: Act) {
  return (
    <button class="glass menu-cell" onClick={onClick}>
      <span class="menu-glass act"><span class={`act-disc ${fill ? 'fill' : ''}`}>{icon ? <Icon name={icon} size={20} /> : `+${count}`}</span></span>
      <span class="menu-text"><b class="h">{title}</b>{sub ? <span>{sub}</span> : null}</span>
    </button>
  );
}

/** On a recipe: what the inventory lacks for it, and "I have it" to tick it without leaving. */
export function MissingBar({ d }: { d: Drink }) {
  useStore();
  const miss = missing(d, have());
  const text = needsText(miss);
  if (!text || guestActive()) return null;
  return (
    <div class="missing-bar">
      <span>{t('menu_needs', text)}</span>
      <button class="link-action" onClick={() => miss.forEach((n) => tick(n[0], true))}><Icon name="Check" size={16} /><span>{t(miss.length > 1 ? 'unlock_have_all' : 'unlock_have')}</span></button>
    </div>
  );
}
