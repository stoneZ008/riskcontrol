import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import { mockPlugin } from './mock/plugin';

export default defineConfig({
  plugins: [react(), mockPlugin()],
  server: {
    port: 5173,
  },
  build: {
    outDir: 'dist',
  },
});
