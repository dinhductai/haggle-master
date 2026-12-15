import { loadEnv } from 'vite';
import { defineConfig } from 'vitest/config';
import { externalDirs } from './build/externalDirs.ts';

export default defineConfig(({ mode }) => {
  // Reads frontend/.env.local as well as the shell, without the VITE_ prefix filter.
  const env = { ...loadEnv(mode, process.cwd(), ''), ...process.env };

  return {
    plugins: [
      externalDirs([
        { prefix: '/content/', dir: env.GAME_CONTENT_DIR, envVar: 'GAME_CONTENT_DIR' },
        { prefix: '/assets/art/', dir: env.GAME_ART_DIR, envVar: 'GAME_ART_DIR' },
      ]),
    ],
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
          manualChunks: (id: string) => (id.includes('node_modules/phaser') ? 'phaser' : undefined),
        },
      },
      chunkSizeWarningLimit: 1600,
    },
    test: {
      environment: 'node',
      include: ['src/**/*.test.ts', 'build/**/*.test.ts'],
    },
  };
});
