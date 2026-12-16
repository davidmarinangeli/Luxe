import { render } from 'preact';
import { App } from './app';
import { currentLang } from './i18n';
import './styles.css';

document.documentElement.lang = currentLang();
// Chrome/Android offers its own install prompt: keep it for the Settings button.
addEventListener('beforeinstallprompt', (e) => { e.preventDefault(); (window as any).luxeInstall = e; });
render(<App />, document.getElementById('app')!);

// Offline: the service worker keeps the app shell and every asset it has loaded.
if ('serviceWorker' in navigator && import.meta.env.PROD) {
  navigator.serviceWorker.register(`${import.meta.env.BASE_URL}sw.js`);
}
