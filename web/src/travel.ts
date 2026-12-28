// Moving between screens: one opened comes in from the right, going back leaves that way, a place of the menu only fades.
// To the cups and back the same cup stands in both: the old screen stays until the new one lies over it.
// The browser holds a picture of the old screen while the new one is made; one that cannot simply shows the new one.
import { options } from 'preact';

export function travel(way: 'in' | 'out' | 'swap' | 'stay', change: () => void) {
  const doc = document as Document & { startViewTransition?: (f: () => void) => { finished: Promise<void>; ready: Promise<void> } };
  if (!doc.startViewTransition || document.hidden || matchMedia('(prefers-reduced-motion: reduce)').matches) { change(); return; }
  document.documentElement.dataset.way = way;
  const v = doc.startViewTransition(() => {
    // The new screen has to be there when this returns, so it is drawn at once.
    const was = options.debounceRendering;
    options.debounceRendering = (f) => f();
    try { change(); } finally { options.debounceRendering = was; }
  });
  // One started while another runs cuts it short: nothing to do about it.
  v.ready.catch(() => {}); v.finished.catch(() => {});
}
