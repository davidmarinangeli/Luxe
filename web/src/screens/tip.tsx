// The bubble of a tip (TipLayer on the phone): steel, with a tail on the thing it is about, and an amber ring around that thing. It
// closes with its button, with a tap on the thing itself, or by leaving the screen once it was there long enough to read.
import { useEffect, useLayoutEffect, useRef, useState } from 'preact/hooks';
import { t } from '../i18n';
import { M } from '../machine';
import { STORE } from '../edition';
import { GEMINI_KEY } from '../puck';
import { isLinked } from '../linked';
import { placeOf } from '../place';
import { beans, get, set, shots, storeKeys, today } from '../store';
import { due, firstCoffee, TIPS, type TipFacts, type TipId } from '../tips';
import type { Go, Route } from '../nav';
import { Icon } from '../ui';

const LAST = 'tip.last', key = (id: TipId) => `tip.${id}`;
/** Long enough to read: then leaving the screen counts as seen. */
const READ_MS = 4000;
const GO: Partial<Record<TipId, Route>> = { beans: { name: 'beans', edit: 'new' }, kitchen: { name: 'inventory' }, filter: { name: 'care', topic: 'filter' } };

export const tipFacts = (): TipFacts => ({
  app: 'web', place: placeOf(), shots: shots().length, beans: beans().length,
  kitchen: storeKeys().some((k) => k.startsWith('inv.')), linked: isLinked(), scale: false, key: !!get(GEMINI_KEY), filter: !!get('care.filter'),
  mini: M.models.find((m) => m.id === get('machine.model'))?.isMini ?? false, store: STORE,
  seen: TIPS.filter((id) => get(key(id)) === '1'), last: get(LAST) == null ? null : Number(get(LAST)), today: today(),
});
export function closeTip(id: TipId) { set(key(id), '1'); if (!firstCoffee(id)) set(LAST, String(today())); }
/** Is a tip open? The cup's own hint waits for it. */
export const tipOpen = () => document.querySelector('.tip') != null;

interface At { id: TipId; x: number; y: number; w: number; h: number; W: number; H: number }
/** Where the thing of tip [id] is inside the app, when enough of it can be seen. */
function look(id: TipId, box: HTMLElement): At | null {
  const el = [...box.querySelectorAll<HTMLElement>(`[data-tip~="${id}"]`)].find((e) => e.offsetParent !== null || e.getClientRects().length);
  if (!el) return null;
  const b = box.getBoundingClientRect(), r = el.getBoundingClientRect();
  const a = { id, x: r.left - b.left, y: r.top - b.top, w: r.width, h: r.height, W: b.width, H: b.height };
  const clear = id === 'kitchen' && b.height > b.width ? 90 : 0; // under the floating menu it is not seen
  return a.w && a.y >= 0 && a.y + a.h <= a.H - clear + 1 && a.x + a.w / 2 > 0 && a.x + a.w / 2 < a.W ? a : null;
}

export function TipLayer({ go, quiet }: { go: Go; quiet: boolean }) {
  const [at, setAt] = useState<At | null>(null);
  const layer = useRef<HTMLDivElement>(null), card = useRef<HTMLDivElement>(null), since = useRef(0);
  const [size, setSize] = useState({ w: 0, h: 0 });
  useEffect(() => {
    if (quiet) { setAt(null); return; }
    const box = layer.current!.parentElement!;
    let now: TipId | null = null, ready = 0, last = '', raf = 0;
    const show = (a: At | null) => { const s = JSON.stringify(a); if (s !== last) { last = s; setAt(a); } };
    const gone = () => { if (now && performance.now() - since.current > READ_MS) closeTip(now); now = null; ready = 0; show(null); };
    const step = () => {
      raf = requestAnimationFrame(step);
      if (now) { if (get(key(now)) === '1') { now = null; show(null); return; } const a = look(now, box); if (a) show(a); else gone(); return; }
      // Nothing open: look twice a second, and let the screen settle first.
      if (performance.now() < ready) return;
      const id = document.querySelector('.cup-nudge, .clip-over') ? undefined : due(tipFacts()).find((x) => look(x, box));
      if (id && ready > 0) { now = id; since.current = performance.now(); show(look(id, box)); } else ready = id ? performance.now() + 900 : 0;
      if (!id) ready = 0;
    };
    raf = requestAnimationFrame(step);
    // Who touches the thing does not need the tip any more.
    const touch = (e: Event) => { if (now && (e.target as Element).closest?.(`[data-tip~="${now}"]`)) closeTip(now); };
    box.addEventListener('click', touch, true);
    return () => { cancelAnimationFrame(raf); box.removeEventListener('click', touch, true); };
  }, [quiet]);
  useLayoutEffect(() => { const c = card.current; if (c && (c.offsetWidth !== size.w || c.offsetHeight !== size.h)) setSize({ w: c.offsetWidth, h: c.offsetHeight }); });
  const a = at, M8 = 16, GAP = 14;
  const cx = a ? a.x + a.w / 2 : 0;
  // Over the thing, else under it, else beside it; beside the menu that stands at the left, always.
  const menu = !!a && a.x < 20 && a.w < 90 && a.W > a.H;
  const side = !a ? 'above' : menu ? 'right' : a.y - GAP - size.h > 8 ? 'above' : a.y + a.h + GAP + size.h < a.H - 8 ? 'below' : a.x - GAP - size.w > 8 ? 'left' : 'right';
  const flat = side === 'left' || side === 'right';
  const edge = a && a.W > a.H && document.querySelector('.nav2') ? 72 : M8;
  const left = !a ? 0 : side === 'right' ? a.x + a.w + GAP : side === 'left' ? a.x - GAP - size.w : Math.max(edge, Math.min(a.W - M8 - size.w, cx - size.w / 2));
  const cy = a ? a.y + a.h / 2 : 0;
  const top = !a ? 0 : flat ? Math.max(8, Math.min(a.H - 8 - size.h, cy - size.h / 2)) : side === 'above' ? a.y - GAP - size.h : a.y + a.h + GAP;
  const tail = flat ? Math.max(22, Math.min(size.h - 22, cy - top)) : Math.max(22, Math.min(size.w - 22, cx - left));
  const route = a ? GO[a.id] : undefined;
  return (
    <div class="tips" ref={layer}>
      {a ? (
        <>
          <i class="tip-ring" style={{ left: `${a.x - 5}px`, top: `${a.y - 5}px`, width: `${a.w + 10}px`, height: `${a.h + 10}px` }} />
          <div key={a.id} ref={card} role="status" data-id={a.id} class={`tip ${side} ${size.h ? 'in' : ''}`} style={{ left: `${left}px`, top: `${top}px`, '--tail': `${tail}px` } as any}>
            <b class="h">{t(`tip_${a.id}`)}</b><p>{t(`tip_${a.id}_body`)}</p>
            <div class="tip-acts">{route ? <button class="tip-go" onClick={() => { closeTip(a.id); go(route); }}>{t(`tip_${a.id}_go`)}<Icon name="Chevron" size={14} /></button> : null}<button onClick={() => closeTip(a.id)}>{t('tip_close')}</button></div>
          </div>
        </>
      ) : null}
    </div>
  );
}
