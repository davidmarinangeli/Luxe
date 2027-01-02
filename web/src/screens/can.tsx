// "What Luxe can do" (CanScreen on the phone): everything on one page, each with its picture and one sentence; a tap goes there. What
// was used has a tick, so what is left to try stands out.
import type { ComponentChildren } from 'preact';
import { t } from '../i18n';
import { drinkById, type Profile } from '../machine';
import { DrinkGlass, glassOf } from '../glass';
import { STORE } from '../edition';
import { GEMINI_KEY } from '../puck';
import { GUEST_DRINKS } from '../guest';
import { myDrinks } from '../mine';
import { placeOf } from '../place';
import { beans, get, shots, storeKeys, useStore } from '../store';
import { BackButton, Icon } from '../ui';
import type { Go, Route } from '../nav';
import { PlaceArt } from './places';
import { Thing } from './things';

interface Can { id: string; title?: string; pic: ComponentChildren; to: Route; used: boolean }
/** Painted like the machine and the kitchen: on this page everything is a thing one could touch. */
const thing = (id: string) => <Thing id={`o_${id}`} h={70} />;
const has = (start: string) => storeKeys().some((k) => k.startsWith(start));

export function CanDo({ p, go }: { p: Profile; go: Go }) {
  useStore();
  const first = drinkById(p.drinks.find((x) => x.startsWith('espresso')) ?? p.drinks[0])!;
  const all = shots(), last = all[all.length - 1];
  const glass = (id: string, max = 62) => { const d = drinkById(p.drinks.includes(id) ? id : first.id)!; return <DrinkGlass spec={glassOf(d)} scale={.8} max={max} />; };
  const groups: [string, Can[]][] = [
    ['can_coffee', [
      { id: 'guide', pic: glass('recipe_cappuccino'), to: { name: 'guide', id: first.id }, used: all.length > 0 },
      { id: 'mic', pic: thing('ear'), to: { name: 'setup', at: 'audio' }, used: get('audio.mic') === 'yes' },
      { id: 'coach', pic: thing('dial'), to: last ? { name: 'coach', shot: last.id } : { name: 'guide', id: first.id }, used: all.some((x) => x.taste) },
      { id: 'log', pic: thing('log'), to: { name: 'log' }, used: all.length > 0 },
    ]],
    ['can_more', [
      { id: 'beans', pic: thing('bag'), to: beans().length ? { name: 'beans' } : { name: 'beans', edit: 'new' }, used: beans().length > 0 },
      { id: 'kitchen', title: 'inv_title', pic: <><Thing id="oat" h={56} /><Thing id="vanilla" h={56} /></>, to: { name: 'inventory' }, used: has('inv.') },
      { id: 'own', pic: glass('cr_caramel_macchiato'), to: { name: 'mine' }, used: myDrinks().length > 0 },
      { id: 'cups', pic: thing('cup'), to: { name: 'cup', id: first.id }, used: get('cup') != null || has('cup.') },
      ...(STORE ? [] : [{ id: 'puck', pic: thing('puck'), to: { name: 'setup', at: 'ai' } as Route, used: !!get(GEMINI_KEY) }]),
    ]],
    ['can_machine', [
      { id: 'care', pic: thing('filter'), to: { name: 'care' }, used: has('care.') },
      { id: 'guest', pic: thing('menu'), to: { name: 'setup', at: 'guest' }, used: get(GUEST_DRINKS) != null },
      { id: 'dock', pic: <PlaceArt kind="dock" h={60} />, to: { name: 'setup', at: 'dock' }, used: placeOf() === 'dock' },
    ]],
  ];
  return (
    <main class="page can">
      <div class="title-row"><BackButton onClick={() => (history.length > 1 ? history.back() : go({ name: 'home' }, true))} /><h1 class="h title">{t('can_title')}</h1></div>
      {groups.map(([head, list]) => (
        <section><h2 class="h head">{t(head)}</h2><div class="can-list">{list.map((x) => (
          <button class="glass can-row" onClick={() => go(x.to)}>
            <span class="can-pic">{x.pic}</span>
            <span class="grow"><b class="h">{t(x.title ?? `can_${x.id}`)}</b><small>{t(`can_${x.id}_body`)}</small></span>
            {x.used ? <span class="can-used" aria-label={t('can_used')}><Icon name="Check" size={16} /></span> : <Icon name="Chevron" size={18} />}
          </button>
        ))}</div></section>
      ))}
    </main>
  );
}
