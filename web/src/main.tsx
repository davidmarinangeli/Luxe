import { render } from 'preact';
import { App } from './app';
import { currentLang } from './i18n';
import { fitViewport } from './fit';
import { listenForInstall } from './install';
import { bootGuestFromHash } from './guest';
import { listenForFirstTap } from './sound';
import { startLink } from './linked';
import { startCount } from './count';
import { installShell } from './shell';
import './styles.css';
import './look.css';
import './welcome.css';

// The iPhone app's shell stands in for what its web view lacks (shell.ts). Nothing in a browser.
installShell();
// A host's countertop QR (#guest=…): the host's menu in an in-memory sandbox, before anything reads the store.
bootGuestFromHash();
// One anonymous tick a day for the visitor totals (count.ts), read before the app cleans the address.
startCount();
document.documentElement.lang = currentLang();
// Chrome/Android's install prompt: kept for the "Install" chip on Home and the Settings button (install.ts).
listenForInstall();
render(<App />, document.getElementById('app')!);
// Linked to a dock: drinks and inventory follow each other (linked.ts).
startLink();
// A phone on its side gets the dock's layout at the dock's width, scaled to the screen (fit.ts).
fitViewport();
listenForFirstTap();

// Offline: the service worker keeps the app shell and every asset it has loaded.
if ('serviceWorker' in navigator && import.meta.env.PROD) {
  navigator.serviceWorker.register(`${import.meta.env.BASE_URL}sw.js`);
}
