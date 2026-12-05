import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import tailwindcss from '@tailwindcss/vite';
import path from 'node:path';

export default defineConfig({
  plugins: [react(), tailwindcss()],
  resolve: {
    alias: {
      '@': path.resolve(import.meta.dirname, 'src'),
    },
  },
  server: {
    port: 5173,
    proxy: {
      // Proxies browser requests to the Java Spring Boot REST API only.
      // The frontend never communicates directly with the Python ML engine.
      '/api': {
        target: process.env.VITE_JAVA_BACKEND_ORIGIN || 'http://localhost:8085',
        changeOrigin: true,
      },
    },
  },
});
