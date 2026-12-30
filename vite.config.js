import { defineConfig } from 'vite';
import vue from '@vitejs/plugin-vue';

// Ящик: Vue 3, без роутера. minSdk = 24 (Android 7.0): системный WebView
// на Android 7-9 — Chrome 50-80, он не разбирает ES2020 (?. ?? ??= ||= &&=).
// target 'es2018' + scripts/es-target-gate.mjs (разбор бандла, не греп).
export default defineConfig({
  plugins: [vue()],
  build: {
    target: 'es2018',
    outDir: 'dist',
  },
});
