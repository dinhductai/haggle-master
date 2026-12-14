import { defineConfig } from 'vitest/config';

export default defineConfig({
  server: {
    port: 5180,
    strictPort: true,
    proxy: {
      // game-service in dev; the BFF takes this role from M3.
      '/api': 'http://localhost:8081',
    },
  },
  build: {
    rolldownOptions: {
      output: {
        // Phaser is ~1.2 MB minified; keep it in its own long-cached chunk.
        manualChunks: (id) => (id.includes('node_modules/phaser') ? 'phaser' : undefined),
      },
    },
    chunkSizeWarningLimit: 1600,
  },
  test: {
    environment: 'node',
    include: ['src/**/*.test.ts'],
  },
});
