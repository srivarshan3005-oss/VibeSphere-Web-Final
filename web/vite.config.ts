/// <reference types="vitest/config" />
import { defineConfig, loadEnv } from 'vite';
import react from '@vitejs/plugin-react';

// https://vite.dev/config/
export default defineConfig(({ mode }) => {
  // GitHub Pages serves the site under /<repo>/, so the deploy workflow sets VITE_BASE_PATH=/VibeSphere-Web-Final/.
  const env = loadEnv(mode, '.', '');
  return {
  base: env.VITE_BASE_PATH || '/',
  plugins: [react()],
  server: { port: 5173, strictPort: true },
  preview: { port: 4173, strictPort: true },
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: ['./src/test/setup.ts'],
    css: false,
    restoreMocks: true,
    testTimeout: 20000,
  },
  };
});
