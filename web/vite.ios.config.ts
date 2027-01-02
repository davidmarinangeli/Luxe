import { defineConfig } from 'vite';
import preact from '@preact/preset-vite';

// The web app inside the iPhone app (ios/): `npm run ios` builds it into ios/web, which Xcode copies into the app.
// Only the app itself: no service worker (the files are on the phone already) and never gear.html, which has shop links.
export default defineConfig({
  base: '/',
  plugins: [preact()],
  build: { outDir: '../ios/web', emptyOutDir: true, rollupOptions: { input: 'index.html' } },
  server: { fs: { allow: ['..'] } },
});
