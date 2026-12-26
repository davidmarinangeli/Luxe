// The Menu (MenuPanel on the phone): composed drinks in compact cells grouped by kind, glass at the left, three rows on
// the dock and one list on a phone. A switch shows what My inventory can make or every recipe (David, 2026-12-21, "B ·
// Shelf"): a recipe missing something is dimmed and names what it needs, and still opens.
import type { ComponentChildren } from 'preact';
import { useEffect, useRef, useState } from 'preact/hooks';
import { t } from '../i18n';
import { M, drinkName, type Drink, type Profile } from '../machine';
import { DrinkGlass, glassOf } from '../glass';
import { set, useStore } from '../store';
import { guestActive } from '../guest';
import { Icon, useDock, type IconName } from '../ui';
import { have, ingName, keepMenuMode, menuDrinks, menuGroups, missing, needsText, showAll, tick, unlocks } from '../pantry';
import { fresh } from '../linked';
import type { Go } from '../nav';
import { Spec, openDrink } from './home';

export function Menu({ p, go, chips }: { p: Profile; go: Go; chips: ComponentChildren }) {
  useStore();
  useEffect(keepMenuMode, []);
  const dock = useDock();
  const h = have();
  const all = menuDrinks(p);
  const inKitchen = all.filter((d) => !missing(d, h).length);
  const every = showAll();
  const groups = menuGroups(every ? all : inKitchen, h);
  const u = unlocks(all, h);
  const [current, setCurrent] = useState<string>();
  const shownKind = groups.some((g) => g.kind === current && g.items.length) ? current : groups.find((g) => g.items.length)?.kind;
  const row = useRef<HTMLDivElement>(null);
  const chipRow = useRef<HTMLDivElement>(null);
  const [edges, setEdges] = useState({ back: false, more: false });
  const frame = useRef(0);
  // A tapped chip stays lit until the list is moved by hand: a group near the end cannot reach the top or left edge.
  const tapped = useRef(false);
  // Measured once a frame, and rendered again only when an edge or the kind in view changes.
  const measure = () => {
    frame.current = 0;
    const el = row.current;
    if (!el) return;
    const back = el.scrollLeft > 2, more = el.scrollLeft + el.clientWidth < el.scrollWidth - 2;
    setEdges((e) => (e.back === back && e.more === more ? e : { back, more }));
    if (tapped.current) return;
    const from = el.getBoundingClientRect().left;
    const marks = [...el.querySelectorAll<HTMLElement>('[data-kind]')];
    const past = marks.filter((m) => (dock ? m.getBoundingClientRect().left <= from + 60 : m.getBoundingClientRect().top < 140));
    setCurrent((past[past.length - 1] ?? marks[0])?.dataset.kind);
  };
  const sync = () => { frame.current ||= requestAnimationFrame(measure); };
  useEffect(() => {
    const ro = new ResizeObserver(sync);
    if (row.current) ro.observe(row.current);
    const page = row.current?.closest('.scr'); // the page's own scroll box
    page?.addEventListener('scroll', sync, { passive: true });
    return () => { ro.disconnect(); page?.removeEventListener('scroll', sync); cancelAnimationFrame(frame.current); frame.current = 0; };
  }, [dock, every]);
  // The lit chip follows the list into view.
  useEffect(() => {
    const box = chipRow.current, on = box?.querySelector<HTMLElement>('.on');
    if (box && on) box.scrollTo({ left: on.offsetLeft - box.offsetLeft - 24, behavior: 'smooth' });
  }, [shownKind]);
  const jump = (kind: string) => {
    tapped.current = true;
    setCurrent(kind);
    row.current?.querySelector(`[data-kind="${kind}"]`)?.scrollIntoView({ behavior: 'smooth', inline: 'start', block: 'start' });
  };
  const byHand = () => { tapped.current = false; };
  const mode = (on: boolean) => {
    byHand();
    set('menu.all', on ? '1' : '0');
    row.current?.scrollTo({ left: 0 });
  };
  return (
    <main class="page home-cat menu">
      {chips}
      <div class="menu-bar">
        <div class="segmented menu-switch">
          <button class={every ? '' : 'on'} aria-pressed={!every} onClick={() => mode(false)}>{t('menu_inventory')} <b>{inKitchen.length}</b></button>
          <button class={every ? 'on' : ''} aria-pressed={every} onClick={() => mode(true)}>{t('menu_all')} <b>{all.length}</b></button>
        </div>
        <button class="round-ic glass menu-inv" aria-label={t('inv_edit')} onClick={() => go({ name: 'inventory' })}><Icon name="ShoppingList" size={20} /></button>
        <div class="kind-chips" ref={chipRow}>
          {groups.filter((g) => g.items.length).map((g) => (
            <button class={`kind-chip ${g.kind === shownKind ? 'on' : ''}`} key={g.kind} onClick={() => jump(g.kind)}>
              <span>{t(M.menuKinds[g.kind])}</span><b>{g.items.length}</b>{g.kind === 'mine' && g.items.some((d) => fresh()[d.id]) ? <i class="news" /> : null}
            </button>
          ))}
        </div>
      </div>
      <div ref={row} class={`menu-shelf ${edges.back ? 'back' : ''} ${edges.more ? 'more' : ''}`} onScroll={sync} onPointerDown={byHand} onWheel={byHand}>
        {groups.map((g) => (
          <Group key={g.kind} kind={g.kind} label={t(M.menuKinds[g.kind])}>
            {[...g.items].sort((a, b) => Number(!fresh()[a.id]) - Number(!fresh()[b.id])).map((d) => <DrinkCell key={d.id} d={d} needs={needsText(missing(d, h))} dock={dock} onClick={() => openDrink(d, go)} />)}
            {g.kind === 'mine' ? <ActCell icon="Plus" fill title={t('my_new')} onClick={() => go({ name: 'mine' })} /> : null}
          </Group>
        ))}
        {!every && inKitchen.length < all.length ? (
          <Group label={t('unlock_title')}>
            {u.slice(0, 2).map(([ing, ds]) => <ActCell key={ing.id} count={ds.length} title={ingName(ing)} sub={dock ? t('unlock_title') : undefined} onClick={() => go({ name: 'unlock' })} />)}
            <ActCell icon="Book" title={t('menu_all_recipes')} onClick={() => mode(true)} />
          </Group>
        ) : null}
      </div>
    </main>
  );
}

function Group({ kind, label, children }: { kind?: string; label: string; children: ComponentChildren }) {
  return (
    <section class="menu-group" data-kind={kind}>
      <h2 class="lab">{label}</h2>
      <div class="menu-cells">{children}</div>
    </section>
  );
}

function DrinkCell({ d, needs, dock, onClick }: { d: Drink; needs: string | null; dock: boolean; onClick: () => void }) {
  const from = fresh()[d.id];
  const spec = glassOf(d), name = drinkName(d), line = from ? t('link_from', from) : needs && `+ ${needs}`;
  return (
    <button class={`glass menu-cell ${needs ? 'need' : ''}`} onClick={onClick}>
      {from ? <i class="news" /> : null}
      <span class="menu-glass"><DrinkGlass spec={spec} scale={Math.min(.72, (dock ? 44 : 48) / spec.h)} steam={false} /></span>
      <span class="menu-text"><b class={`h ${name.length > 28 ? 'long' : ''}`}>{name}</b><span class={line && line.length > 30 ? 'long' : ''}>{line ?? <Spec d={d} />}</span></span>
    </button>
  );
}

/** A cell that does something else: a new drink, what one more item would add, every recipe. */
function ActCell({ icon, count, fill, title, sub, onClick }: { icon?: IconName; count?: number; fill?: boolean; title: string; sub?: string; onClick: () => void }) {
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
