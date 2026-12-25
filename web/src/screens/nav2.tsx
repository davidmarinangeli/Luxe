// The menu, always there: a brushed-steel strip like the machine's body, four places engraved in it, a black-glass
// window with an amber light where you are. Left rail on the dock (two above the notch, two below), bottom bar on a phone.
import { useEffect, useState } from 'preact/hooks';
import { t } from '../i18n';
import { get, today, useStore } from '../store';
import { Icon, type IconName } from '../ui';
import type { Go, Route } from '../nav';

/** The water filter is the only job with a date: two months after it went in. */
export const careDue = () => { const f = Number(get('care.filter')); return !!f && today() - f >= 58; };

const PLACES: { k: string; ic: IconName; label: string; route: Route; of: string[] }[] = [
  { k: 'drinks', ic: 'Cup', label: 'Drinks', route: { name: 'home' }, of: ['home', 'guide', 'mine', 'import', 'unlock', 'inventory'] },
  { k: 'beans', ic: 'Bean', label: 'Beans', route: { name: 'beans' }, of: ['beans', 'log', 'coach', 'puck'] },
  { k: 'care', ic: 'Drop', label: 'Care', route: { name: 'care' }, of: ['care'] },
  { k: 'settings', ic: 'Dial', label: 'Settings', route: { name: 'setup' }, of: ['setup', 'support', 'pair'] },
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
  const small = useSmall(JSON.stringify(route));
  return (
    <nav class={`nav2 ${small ? 'small' : ''}`} aria-label="Menu">
      {PLACES.map((p) => {
        const on = p.of.includes(route.name);
        return (
          <button class={on ? 'on' : ''} aria-label={p.label} aria-current={on ? 'page' : undefined} onClick={() => go(p.route, true)}>
            <span class="n-ic"><Icon name={p.ic} size={23} />{p.k === 'care' && careDue() ? <i class="due" /> : null}</span>
            <span>{p.label}</span>
          </button>
        );
      })}
    </nav>
  );
}
void t;
