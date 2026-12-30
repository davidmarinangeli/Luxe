// The drinks: the first screen (start.tsx) and the page of every drink (menu.tsx), with the tile both guests and it use.
import { t, num } from '../i18n';
import { M, drinkName, type Drink, type Profile } from '../machine';
import { baseMilk } from '../steps';
import { DrinkGlass, glassOf } from '../glass';
import { get } from '../store';
import { useEffect, useRef, useState } from 'preact/hooks';
import { useDock } from '../ui';
import { Start } from './start';
import { Drinks } from './menu';
import { basketShort, glyph, outOf, type Go } from '../nav';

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
  if (d.froth) return <>{t('spec_froth')}</>;
  return <>{basketShort(d)}</>;
}

export function DrinkTile({ d, onClick, i = 0, scale = 1, line }: { d: Drink; onClick: () => void; i?: number; scale?: number; line?: string | null }) {
  return (
    <button class={`glass tile ${line ? 'need' : ''}`} style={{ animationDelay: `${i * 40}ms` }} onClick={onClick}>
      <span class="tile-glass"><DrinkGlass spec={glassOf(d)} scale={scale} /></span>
      <span class="tile-text">
        <span class="h name">{drinkName(d)}</span>
        <span class="spec">{line ?? <Spec d={d} />}</span>
      </span>
    </button>
  );
}

export function openDrink(d: Drink, go: Go) {
  go({ name: 'guide', id: d.id });
}

export function Home({ p, cat, go }: { p: Profile; cat?: string; go: Go }) {
  return cat ? <Drinks p={p} cat={cat} go={go} /> : <Start p={p} go={go} />;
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
