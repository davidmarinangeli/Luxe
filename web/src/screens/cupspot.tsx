// The cup under the spouts is the way to the other cups: a button without a look of its own, over the painted one. Now and then the cup says so itself.
import type { RefObject } from 'preact';
import { useEffect, useLayoutEffect, useState } from 'preact/hooks';
import { cupOf, nudgeDue, nudged } from '../cupchoice';
import { glassOf } from '../glass';
import { vesselOf } from '../glassart';
import { t } from '../i18n';
import type { Drink } from '../machine';
import { tipOpen } from './tip';
import type { Spot } from './brewscene';

/** The drink has poured itself by then; the words stay long enough to read twice. */
const WAIT = 4200, SAY = 7000;

export function CupSpot({ d, box, spot, open, onNudge }: { d: Drink; box: RefObject<HTMLElement | null>; spot: (w: number, h: number) => Spot; open: () => void; onNudge: (on: boolean) => void }) {
  const [at, set] = useState<Spot | null>(null), [say, setSay] = useState(false), v = vesselOf(glassOf(d));
  useLayoutEffect(() => {
    const el = box.current!.querySelector('.brewscene')!, look = () => set(spot(el.clientWidth, el.clientHeight)), o = new ResizeObserver(look);
    look(); o.observe(el); return () => o.disconnect();
  }, [spot]);
  useEffect(() => {
    if (!nudgeDue()) return;
    let id = 0;
    // One thing at a time: a tip that is open goes first.
    const start = () => { if (tipOpen()) { id = window.setTimeout(start, 1000); return; } nudged(false); setSay(true); onNudge(true); id = window.setTimeout(() => { setSay(false); onNudge(false); }, SAY); };
    id = window.setTimeout(start, WAIT);
    return () => { clearTimeout(id); onNudge(false); };
  }, []);
  if (!at) return null;
  const half = at.unit * v.h * v.ratio / 2, wide = Math.max(half + 16, at.unit * .7), high = at.unit * Math.max(v.h + .15, 1.25), edge = at.x - half * (cupOf(d.id) === 'porcelain' ? 1 + 2 * v.side : 1) - 16; // its saucer reaches out, a handle is at the other side
  return <>
    <button class="cup-spot" aria-label={t('cup_change')} style={{ left: `${at.x - wide}px`, top: `${at.y - high}px`, width: `${wide * 2}px`, height: `${high + 6}px` }} onClick={() => { nudged(true); open(); }} />
    {say ? <p class="cup-nudge" role="status" style={{ left: `${edge}px`, top: `${at.y - at.unit * .3}px`, maxWidth: `${Math.min(150, edge - 16)}px` }}>{t('cup_nudge')}</p> : null}
  </>;
}
