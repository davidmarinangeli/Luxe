// The menu, always there: a satin pill floating over the page, a black-glass window with an amber sign where you are.
// It stands at the left on the dock (two above the notch, two below) and lies at the bottom on a phone, where it shrinks
// to its signs while you scroll down.
import { useEffect, useState } from 'preact/hooks';
import { t } from '../i18n';
import { get, today, useStore } from '../store';
import { Icon, type IconName } from '../ui';
import { hasFresh } from '../linked';
import { unread } from '../news';
import type { Go, Route } from '../nav';

/** The water filter is the only job with a date: two months after it went in. */
export const careDue = () => { const f = Number(get('care.filter')); return !!f && today() - f >= 58; };

const PLACES: { k: string; ic: IconName; label: string; route: Route; of: string[] }[] = [
  { k: 'drinks', ic: 'Cup', label: 'nav_drinks', route: { name: 'home' }, of: ['home', 'guide', 'mine', 'import', 'unlock', 'inventory'] },
  { k: 'beans', ic: 'Bean', label: 'tab_beans', route: { name: 'beans' }, of: ['beans', 'log', 'coach', 'puck'] },
  { k: 'care', ic: 'Drop', label: 'tab_care', route: { name: 'care' }, of: ['care'] },
  { k: 'settings', ic: 'Dial', label: 'nav_settings', route: { name: 'setup' }, of: ['setup', 'support', 'pair', 'news'] },
];

/** Down shrinks the pill, up (or the top of the page) brings the words back. Small wobbles do nothing. */
function useSmall(key: string) {
  const [small, setSmall] = useState(false);
  useEffect(() => {
    setSmall(false);
    const el = document.querySelector<HTMLElement>('.scr'); if (!el) return;
    let last = el.scrollTop, run = 0;
    const on = () => {
      const y = el.scrollTop, d = y - last, end = el.scrollHeight - el.clientHeight; last = y;
      if (y < 24) { run = 0; setSmall(false); return; }
      if (y > end - 2) return; // the bounce at the end is not a scroll up
      run = Math.sign(d) === Math.sign(run) ? run + d : d;
      if (run > 14) setSmall(true); else if (run < -14) setSmall(false);
    };
    el.addEventListener('scroll', on, { passive: true });
    return () => el.removeEventListener('scroll', on);
  }, [key]);
  return small;
}

export function Nav({ route, go }: { route: Route; go: Go }) {
  useStore();
  // The puck before the shot is a step of the guide; the one after belongs to the shot, so to the beans.
  const place = route.name === 'puck' && route.shot == null ? 'guide' : route.name;
  const small = useSmall(JSON.stringify(route));
  return (
    <nav class={`nav2 ${small ? 'small' : ''}`} aria-label={t('tab_menu')}>
      {PLACES.map((p) => {
        const on = p.of.includes(place);
        return (
          <button class={on ? 'on' : ''} data-tip={{ beans: 'beans', care: 'filter', settings: 'phone' }[p.k]} aria-label={t(p.label)} aria-current={on ? 'page' : undefined} onClick={() => go(p.route, true)}>
            <span class="n-ic"><Icon name={p.ic} size={23} />{(p.k === 'care' && careDue()) || (p.k === 'drinks' && hasFresh()) || (p.k === 'settings' && unread()) ? <i class="due" /> : null}</span>
            <span>{t(p.label)}</span>
          </button>
        );
      })}
    </nav>
  );
}
