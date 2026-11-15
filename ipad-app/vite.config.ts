import { defineConfig } from 'vite';

export default defineConfig({
  base: './',
  server: {
    host: '0.0.0.0',
    port: 8080,
    strictPort: true,
  },
  build: {
    target: 'safari17',
    outDir: 'dist',
    assetsInlineLimit: 0,
    sourcemap: false,
  },
});
