// Three ways to the cups, for David to choose from. Only the one picked stays.
import type { Ref } from 'preact';
import { useLayoutEffect, useState } from 'preact/hooks';
import { t } from '../i18n';
import { CUPS, type Cup } from '../cups';
import { DrinkGlass, glassOf } from '../glass';
import { vesselOf } from '../glassart';
import type { Drink } from '../machine';
import { cupOf } from '../cupchoice';
import type { Spot } from './brewscene';

export const way = () => localStorage.getItem('way') ?? 'now';
const near = (c: Cup, by: number) => CUPS[(CUPS.indexOf(c) + by + CUPS.length) % CUPS.length];

export function CupWay({ d, box, spot, dock, open }: { d: Drink; box: Ref<HTMLElement>; spot: (w: number, h: number) => Spot; dock: boolean; open: () => void }) {
  const [at, set] = useState<(Spot & { w: number }) | null>(null), w = way(), mine = cupOf(d.id), spec = glassOf(d);
  useLayoutEffect(() => { const el = (box as { current: HTMLElement | null }).current!.querySelector('.brewscene')!, look = () => set({ ...spot(el.clientWidth, el.clientHeight), w: el.clientWidth }); look(); const o = new ResizeObserver(look); o.observe(el); return () => o.disconnect(); }, [dock, spot]);
  if (!at || (w !== 'a' && w !== 'b')) return null;
  const cup = (c: Cup, k: number) => <DrinkGlass spec={{ ...spec, cup: c, layers: [], toppings: undefined, hot: false }} scale={at.unit * k / 46} max={at.unit * 1.15 * k / .8} />;
  if (w === 'a') {
    const v = vesselOf(spec), off = at.unit * (v.h * v.ratio / 2 + (dock ? .72 : .78));
    return <>{[-1, 1].map((s) => <button class="cup-mate" key={s} aria-label={t('cup_change')} style={{ left: `${at.x + s * off}px`, top: `${at.y - at.unit * .13}px` }} onClick={open}>{cup(near(mine, s), .74)}</button>)}</>;
  }
  const row = [1, 2, 3].map((n) => near(mine, n * 4 + 1)), room = at.w - at.x;
  return <button class="cup-ledge" aria-label={t('cup_change')} style={{ left: `${at.x + (dock ? at.unit * .8 : Math.max(at.unit, room * .47))}px`, top: `${at.y - at.unit * (dock ? .98 : .92)}px` }} onClick={open}>{row.map((c) => <span key={c}>{cup(c, dock ? .5 : .46)}</span>)}</button>;
}
export const CupFact = ({ d, open }: { d: Drink; open: () => void }) => <button class="cup-fact" aria-label={t('cup_change')} onClick={open}><DrinkGlass spec={{ ...glassOf(d), layers: [], toppings: undefined, hot: false, size: 1 }} scale={.86} max={48} /><span><b>{t(`cup_${cupOf(d.id)}`)}</b><i>{t('cup_short')}</i></span></button>;
