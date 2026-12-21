// PROTOTYPE entry (design session 2026-12-21): the real app opened on the Menu. proto/index.html frames it as the dock
// and as a phone, and tells it which option, kitchen and theme to show.
import { render } from 'preact';
import { App } from './app';
import { fitViewport } from './fit';
import { M } from './machine';
import { del, get, set } from './store';
import './styles.css';

const STOCKED = ['oat', 'caramel', 'chocolate', 'honey', 'cinnamon', 'cocoa', 'cream', 'tonic'];
let fresh = '';
addEventListener('message', (e) => {
  const s = e.data?.luxeProto;
  if (!s) return;
  if (get('theme') !== s.theme) set('theme', s.theme);
  if (s.fresh !== fresh) {
    fresh = s.fresh;
    M.ingredients.forEach((i) => del(`inv.${i.id}`));
    if (fresh) del('menu.all'); else { STOCKED.forEach((i) => set(`inv.${i}`, '1')); set('menu.all', '1'); }
  }
  if (get('proto.menu') !== s.menu) set('proto.menu', s.menu);
});
render(<App />, document.getElementById('app')!);
fitViewport();
setTimeout(() => {
  dispatchEvent(new PopStateEvent('popstate', { state: { name: 'home', cat: 'menu' } }));
  parent.postMessage('luxe-proto-ready', '*');
}, 300); // after the app's own effects have added its popstate listener
