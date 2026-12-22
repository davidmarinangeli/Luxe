// "Buy me a coffee": a shot pours by itself, one button opens Ko-fi, the amount is chosen there. Snow from December
// to February, the counter the rest of the year. Plus the gift button for Home and the milestone pill for Coach.
import { useLayoutEffect, useRef, useState } from 'preact/hooks';
import { isSnowSeason, mountCoffeeScene, type Rect, type Scene } from '../coffeescene';
import { t } from '../i18n';
import { M } from '../machine';
import { get, set } from '../store';
import { BackButton, Cta } from '../ui';
import type { Go } from '../nav';

export const SUPPORT_NUDGE_KEY = 'support.nudge';
export const SUPPORT_MILESTONE_BALANCED = 3;

export function supportUrl(): string {
  const u = (M.supportUrl ?? '').trim();
  return /^https?:\/\//.test(u) ? u : '';
}

export function shouldShowMilestone(balancedCount: number): boolean {
  return supportUrl() !== '' && balancedCount >= SUPPORT_MILESTONE_BALANCED && get(SUPPORT_NUDGE_KEY) !== 'dismissed';
}

/** Gift box with a crema-amber coffee bean gently popping out from the tilted lid. */
export function GiftBeanGlyph({ size = 22 }: { size?: number }) {
  return (
    <svg class="gift-bean-svg" width={size} height={size} viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <g class="gift-bean-pop">
        <ellipse cx="13" cy="7.2" rx="4.2" ry="3.3" transform="rotate(-24 13 7.2)" fill="var(--acc)" />
        <path d="M10.4 7.8c1.4-1.2 3.1.2 4.8-1.2" stroke="var(--on-fill)" stroke-width="1.35" stroke-linecap="round" />
      </g>
      <g class="gift-lid">
        <rect x="3.5" y="10.2" width="17" height="3.5" rx="1.2" stroke="currentColor" stroke-width="1.75" stroke-linejoin="round" />
      </g>
      <rect x="5" y="13.7" width="14" height="7.5" rx="1.8" stroke="currentColor" stroke-width="1.75" stroke-linejoin="round" />
      <line x1="12" y1="14.2" x2="12" y2="20.7" stroke="var(--acc)" stroke-width="2" />
    </svg>
  );
}

/** Compact circular Home top-bar button with the animated gift+bean glyph. */
export function GiftBeanButton({ onClick }: { onClick: () => void }) {
  if (!supportUrl()) return null;
  return (
    <button class="round-ic glass gift-btn" onClick={onClick} aria-label={t('support_cta')} title={t('support_cta')}>
      <GiftBeanGlyph size={20} />
    </button>
  );
}

/** Dismissible milestone pill on Coach Verdict after the 3rd balanced shot. */
export function SupportMilestonePill({ balancedCount, go }: { balancedCount: number; go: Go }) {
  const [gone, setGone] = useState(false);
  if (gone || !shouldShowMilestone(balancedCount)) return null;
  const dismiss = (e: Event) => {
    e.stopPropagation();
    set(SUPPORT_NUDGE_KEY, 'dismissed');
    setGone(true);
  };
  const open = () => {
    set(SUPPORT_NUDGE_KEY, 'dismissed');
    go({ name: 'support' });
  };
  return (
    <div class="support-milestone" role="button" tabIndex={0} onClick={open}>
      <GiftBeanGlyph size={20} />
      <span class="support-milestone-text">{t('support_milestone', balancedCount)}</span>
      <span class="support-milestone-open">{t('support_milestone_open')}</span>
      <button class="support-milestone-x" aria-label={t('web_close')} onClick={dismiss}>×</button>
    </div>
  );
}

/** Where the cup stands. Portrait: above the words, whose top is [textTop]. Landscape: on the right. */
export function cupPlace(w: number, h: number, textTop: number, wide: boolean, snow: boolean) {
  const ch = wide ? Math.min(h * .275, w * .135) : Math.min(textTop * .259, w * .37);
  const y = wide ? h * .87 : textTop * .8525;
  return { cup: { x: wide ? w * .745 : w / 2, y, h: ch }, spoutY: y - ch * 1.42, ground: y - ch * (snow ? .426 : .22) };
}

export function Support({ go, dark }: { go: Go; dark: boolean }) {
  const [thanks, setThanks] = useState(false);
  const [snow] = useState(isSnowSeason);
  const [cup, setCup] = useState<Rect | null>(null);
  const root = useRef<HTMLElement>(null), back = useRef<HTMLCanvasElement>(null), front = useRef<HTMLCanvasElement>(null);
  const words = useRef<HTMLDivElement>(null), action = useRef<HTMLDivElement>(null), scene = useRef<Scene | null>(null);
  const url = supportUrl();

  useLayoutEffect(() => {
    const el = root.current!, calm = matchMedia('(prefers-reduced-motion: reduce)');
    const rectOf = (n: HTMLElement): Rect => { const r = n.getBoundingClientRect(), o = el.getBoundingClientRect(); return { x: r.left - o.left, y: r.top - o.top, w: r.width, h: r.height }; };
    const build = () => {
      scene.current?.stop();
      const w = el.clientWidth, h = el.clientHeight, wide = w > h && w >= 560;
      el.classList.toggle('wide', wide);
      // Landscape: the words stand on the horizon, the button on the snow. Its place depends only on the window.
      if (wide) el.style.setProperty('--horizon', `${cupPlace(w, h, 0, true, true).ground}px`);
      const geo = cupPlace(w, h, rectOf(words.current!).y, wide, snow);
      setCup({ x: geo.cup.x - geo.cup.h * .7, y: geo.cup.y - geo.cup.h * 1.2, w: geo.cup.h * 1.4, h: geo.cup.h * 1.3 });
      const s = mountCoffeeScene({
        back: back.current!, front: front.current!, w, h, dark, snow, geo,
        button: () => rectOf(action.current!.querySelector('button')!), quiet: rectOf(words.current!),
      });
      scene.current = s;
      if (calm.matches) s.still(); else { s.pour(); s.start(); }
    };
    build();
    let alive = true, w = el.clientWidth, h = el.clientHeight;
    // The words move once the web fonts are in.
    if (document.fonts.status !== 'loaded') void document.fonts.ready.then(() => { if (alive) build(); });
    const onSize = new ResizeObserver(() => { if (el.clientWidth !== w || el.clientHeight !== h) { w = el.clientWidth; h = el.clientHeight; build(); } });
    onSize.observe(el);
    calm.addEventListener('change', build);
    return () => { alive = false; onSize.disconnect(); calm.removeEventListener('change', build); scene.current?.stop(); };
  }, [dark]);

  const again = () => { if (!matchMedia('(prefers-reduced-motion: reduce)').matches) { scene.current?.pour(); scene.current?.gust(); } };
  const leave = () => go({ name: 'home' }, true);
  const tip = () => {
    scene.current?.shake();
    if (!url) return;
    window.open(url, '_blank', 'noopener,noreferrer');
    setThanks(true);
  };

  // Both texts are always laid out, so nothing moves when one takes the other's place.
  return (
    <main class={`sup ${snow ? 'snow' : 'counter'}`} ref={root}>
      <canvas ref={back} aria-hidden="true" />
      {cup ? <button class="sup-cup" aria-label={t('support_pour_again')} onClick={again} style={{ left: `${cup.x}px`, top: `${cup.y}px`, width: `${cup.w}px`, height: `${cup.h}px` }} /> : null}
      <BackButton onClick={leave} />
      <div class="sup-words" ref={words} aria-live="polite">
        <div class={thanks ? '' : 'on'} aria-hidden={thanks}><h1 class="h">{t('support_title')}</h1><p>{t('support_body')}</p></div>
        <div class={thanks ? 'on' : ''} aria-hidden={!thanks}><h1 class="h">{t('support_thanks_title')}</h1><p>{t('support_thanks_body')}</p></div>
      </div>
      <div class="sup-act" ref={action}>
        <Cta wide label={t(thanks ? 'support_back' : 'support_cta')} onClick={thanks ? leave : tip} />
        <p class={thanks ? 'off' : ''} aria-hidden={thanks}>{t('support_note')}</p>
      </div>
      <canvas class="front" ref={front} aria-hidden="true" />
    </main>
  );
}
