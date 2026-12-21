// PROTOTYPE (design session 2026-12-21, not wired for release): three ways to show every recipe, not only the ones the
// inventory allows. `proto.menu` = a | b | c picks one; `menu.all` = "1" shows everything, "0" only what the inventory makes.
// English only until David picks one.
import type { ComponentChildren } from 'preact';
import { useEffect, useRef, useState } from 'preact/hooks';
import { t } from '../i18n';
import { M, drinkName, type Drink, type Profile } from '../machine';
import { DrinkGlass, glassOf } from '../glass';
import { get, set, useStore } from '../store';
import { Icon, useDock } from '../ui';
import { have, ingName, ingredient, menuDrinks, missing, tick, unlocks } from '../pantry';
import type { Go } from '../nav';
import { Columns, Spec, openDrink } from './home';

/** "vanilla syrup", "vanilla syrup, matcha", "vanilla syrup + 4 more". */
export function needsLine(d: Drink, h: Set<string>) {
  const names = missing(d, h).map((n) => ingName(ingredient(n[0])).toLowerCase());
  return names.length <= 2 ? names.join(', ') : `${names[0]} + ${names.length - 1} more`;
}

export const allOn = () => {
  const v = get('menu.all');
  // Nobody has touched the inventory yet: start from everything, a new owner would see 9 of 42 otherwise.
  return v == null ? !M.ingredients.some((i) => get(`inv.${i.id}`) != null) : v === '1';
};

type Group = { key: string; label: string; items: Drink[] };

export function AllMenu({ p, go, chips, proto, inventoryMenu }: { p: Profile; go: Go; chips: ComponentChildren; proto: string; inventoryMenu: ComponentChildren }) {
  useStore();
  const dock = useDock();
  const h = have();
  const all = menuDrinks(p);
  const mine = all.filter((d) => !missing(d, h).length);
  const on = allOn();
  // Inside each kind: the ones you can make first, then the fewest things to buy.
  const groups: Group[] = Object.keys(M.menuKinds).map((k) => ({
    key: k, label: t(M.menuKinds[k]),
    items: (on ? all : mine).filter((d) => d.menuKind === k).sort((x, y) => missing(x, h).length - missing(y, h).length),
  })).filter((g) => g.items.length || (proto !== 'a' && g.key === 'mine'))
    // Nothing of your own yet: "New drink" closes the list instead of opening it on an empty group.
    .sort((x, y) => Number(!x.items.length) - Number(!y.items.length));
  const [current, setCurrent] = useState(groups[0]?.key);
  const [jump, setJump] = useState<{ key: string; n: number }>();
  const bar = (
    <div class="am-bar">
      <div class="segmented am-seg">
        <button class={on ? '' : 'on'} aria-pressed={!on} onClick={() => set('menu.all', '0')}>My inventory <b>{mine.length}</b></button>
        <button class={on ? 'on' : ''} aria-pressed={on} onClick={() => set('menu.all', '1')}>All <b>{all.length}</b></button>
      </div>
      <button class="round-ic glass am-inv" aria-label={t('inv_edit')} onClick={() => go({ name: 'inventory' })}><Icon name="ShoppingList" size={20} /></button>
      {proto === 'c' && dock && on ? <span class="am-key"><i>+1</i> items you would need to get</span> : proto === 'c' && dock ? null : (
        <div class="kind-chips">
          {groups.filter((g) => g.items.length).map((g) => (
            <button class={`kind-chip ${g.key === current ? 'on' : ''}`} onClick={() => { setCurrent(g.key); setJump({ key: g.key, n: (jump?.n ?? 0) + 1 }); }}>
              <span>{g.label}</span><b>{g.items.length}</b>
            </button>
          ))}
        </div>
      )}
    </div>
  );
  return (
    <main class={`page home-cat menu am am-${proto}`}>
      {chips}
      {bar}
      {proto === 'a' && !on ? inventoryMenu
        : proto === 'a' ? <Columns groups={groups} go={go} eyebrow={(d) => t(M.sources[d.source ?? 'community'])} needs={(d) => needsLine(d, h)} onKind={setCurrent} jump={jump} />
          : proto === 'b' ? <Shelf groups={groups} go={go} h={h} dock={dock} all={all} more={on ? null : all.length - mine.length} onKind={setCurrent} jump={jump} />
            : <Board groups={groups} go={go} h={h} jump={jump} />}
    </main>
  );
}

function useEdges() {
  const ref = useRef<HTMLDivElement>(null);
  const [e, setE] = useState({ back: false, more: true });
  const sync = () => {
    const el = ref.current;
    if (!el) return;
    const back = el.scrollLeft > 2, more = el.scrollLeft + el.clientWidth < el.scrollWidth - 2;
    setE((o) => (o.back === back && o.more === more ? o : { back, more }));
  };
  useEffect(sync, []);
  return { ref, cls: `${e.back ? 'back' : ''} ${e.more ? 'more' : ''}`, sync };
}

/** B: glass at the left, name and one line at its right; three rows on the dock, one list on a phone. */
function Shelf({ groups, go, h, dock, more, all, onKind, jump }: { groups: Group[]; go: Go; h: Set<string>; dock: boolean; more: number | null; all: Drink[]; onKind: (k: string) => void; jump?: { key: string; n: number } }) {
  const { ref, cls, sync } = useEdges();
  const u = unlocks(all, h);
  useEffect(() => { if (jump) ref.current?.querySelector(`[data-kind="${jump.key}"]`)?.scrollIntoView({ behavior: 'smooth', inline: 'start', block: 'start' }); }, [jump?.n]);
  const onScroll = () => {
    sync();
    const el = ref.current!;
    const left = el.getBoundingClientRect().left;
    const past = [...el.querySelectorAll<HTMLElement>('[data-kind]')].filter((x) => x.getBoundingClientRect().left <= left + 60);
    if (past.length) onKind(past[past.length - 1].dataset.kind!);
  };
  return (
    <div ref={ref} class={`am-shelf ${cls}`} onScroll={onScroll}>
      {groups.map((g) => (
        <section class="am-group" key={g.key} data-kind={g.key}>
          <h2 class="lab">{g.label}</h2>
          <div class="am-cells">
            {g.items.map((d) => {
              const need = missing(d, h).length > 0;
              const spec = glassOf(d);
              return (
                <button class={`glass am-cell ${need ? 'need' : ''}`} onClick={() => openDrink(d, go)}>
                  <span class="am-glass"><DrinkGlass spec={spec} scale={Math.min(.72, (dock ? 44 : 48) / spec.h)} steam={false} /></span>
                  <span class="am-text"><b class="h">{drinkName(d)}</b>{need ? <span class="am-need">+ {needsLine(d, h)}</span> : <span><Spec d={d} /></span>}</span>
                </button>
              );
            })}
            {g.key === 'mine' ? (
              <button class="glass am-cell act" onClick={() => go({ name: 'mine' })}>
                <span class="am-glass"><span class="am-plus"><Icon name="Plus" size={20} /></span></span>
                <span class="am-text"><b class="h">{t('my_new')}</b></span>
              </button>
            ) : null}
          </div>
        </section>
      ))}
      {more ? (
        <section class="am-group">
          <h2 class="lab">Not in your inventory</h2>
          <div class="am-cells">
            {u.slice(0, 2).map(([ing, ds]) => (
              <button class="glass am-cell act" onClick={() => go({ name: 'unlock' })}>
                <span class="am-glass"><span class="am-plus n">+{ds.length}</span></span>
                <span class="am-text"><b class="h">{ingName(ing)}</b><span>{ds.length === 1 ? drinkName(ds[0]) : `${ds.length} more drinks`}</span></span>
              </button>
            ))}
            <button class="glass am-cell act" onClick={() => set('menu.all', '1')}>
              <span class="am-glass"><Icon name="Book" size={24} /></span>
              <span class="am-text"><b class="h">Show all</b><span>{more} more recipes</span></span>
            </button>
          </div>
        </section>
      ) : null}
    </div>
  );
}

/** C: the café's board. Names only, flowing in columns under their kind; a disc counts what is missing. */
function Board({ groups, go, h, jump }: { groups: Group[]; go: Go; h: Set<string>; jump?: { key: string; n: number } }) {
  const { ref, cls, sync } = useEdges();
  useEffect(() => { if (jump) ref.current?.querySelector(`[data-kind="${jump.key}"]`)?.scrollIntoView({ behavior: 'smooth', block: 'start' }); }, [jump?.n]);
  return (
    <div ref={ref} class={`am-board ${cls}`} onScroll={sync}>
      {groups.map((g) => [
        <h2 class="lab" data-kind={g.key}>{g.label}</h2>,
        ...g.items.map((d) => {
          const n = missing(d, h).length;
          return <button class={`am-line ${n ? 'need' : ''}`} onClick={() => openDrink(d, go)}><b class="h">{drinkName(d)}</b>{n ? <i aria-label={`needs ${needsLine(d, h)}`}>+{n}</i> : null}</button>;
        }),
        g.key === 'mine' ? <button class="am-line act" onClick={() => go({ name: 'mine' })}><b class="h">{t('my_new')}</b><Icon name="Plus" size={18} /></button> : null,
      ])}
    </div>
  );
}

/** On the recipe itself: what is missing, and "I have it" to tick it without leaving. */
export function MissingBar({ d }: { d: Drink }) {
  useStore();
  if (!get('proto.menu')) return null;
  const h = have();
  const miss = missing(d, h);
  if (!miss.length) return null;
  return (
    <div class="am-missing">
      <span>Needs <b>{needsLine(d, h)}</b></span>
      <button class="link-action" onClick={() => miss.forEach((n) => tick(n[0], true))}><Icon name="Check" size={16} /><span>{miss.length > 1 ? 'I have them' : t('unlock_have')}</span></button>
    </div>
  );
}
