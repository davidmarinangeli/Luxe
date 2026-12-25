import { defineConfig } from 'vite';
import preact from '@preact/preset-vite';
export default defineConfig({ base: './', plugins: [preact()], publicDir: 'public', server: { fs: { allow: ['..', '../..', '/home/user/Luxe'] } }, build: { outDir: '/tmp/protodist', emptyOutDir: true, rollupOptions: { input: 'proto.html' } } });
