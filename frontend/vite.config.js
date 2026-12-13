import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// ビルド結果は Java サーバーが配信する backend/web に出力する
export default defineConfig({
  plugins: [react()],
  build: {
    outDir: '../backend/web',
    emptyOutDir: true,
  },
  server: {
    proxy: { '/api': 'http://localhost:8080' },
  },
});
