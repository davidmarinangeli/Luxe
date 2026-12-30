/// <reference types="vitest/config" />
import { defineConfig } from 'vite';
import preact from '@preact/preset-vite';

// GitHub Pages serves the site under /Luxe/; LUXE_BASE overrides it (e.g. "/" for a custom domain).
export default defineConfig({
  base: process.env.LUXE_BASE ?? '/Luxe/',
  plugins: [preact()],
  // gear.html is its own page (what to buy, with shop links), outside the app.
  build: { rollupOptions: { input: ['index.html', 'gear.html'] } },
  server: { fs: { allow: ['..'] } },
  test: { setupFiles: ['src/test-setup.ts'], css: { include: [/\?raw/] } },
});
