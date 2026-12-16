import { render } from 'preact';
import { App } from './app';
import { currentLang } from './i18n';
import { listenForInstall } from './install';
import './styles.css';

document.documentElement.lang = currentLang();
// Chrome/Android's install prompt: kept for the "Install" chip on Home and the Settings button (install.ts).
listenForInstall();
render(<App />, document.getElementById('app')!);

// Offline: the service worker keeps the app shell and every asset it has loaded.
if ('serviceWorker' in navigator && import.meta.env.PROD) {
  navigator.serviceWorker.register(`${import.meta.env.BASE_URL}sw.js`);
}
