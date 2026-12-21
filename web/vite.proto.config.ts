import { defineConfig } from 'vite';
import preact from '@preact/preset-vite';

// The clickable Menu prototype: `npx vite build -c vite.proto.config.ts` → /tmp/luxe-proto, relative paths.
export default defineConfig({ root: 'proto', base: './', publicDir: false, plugins: [preact()], build: { outDir: '/tmp/luxe-proto', emptyOutDir: true, rollupOptions: { input: ['proto/index.html', 'proto/app.html'] } }, server: { fs: { allow: ['../..'] } } });
