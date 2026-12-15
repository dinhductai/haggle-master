import path from 'node:path';
import { describe, expect, it } from 'vitest';
import { resolveMounted, type Mount } from './externalDirs';

const content = path.resolve('/game/content');
const mounts: Mount[] = [
  { prefix: '/content/', dir: content, envVar: 'GAME_CONTENT_DIR' },
  { prefix: '/assets/art/', dir: undefined, envVar: 'GAME_ART_DIR' },
];

describe('resolveMounted', () => {
  it('maps a prefix to a file in its folder', () => {
    expect(resolveMounted('/content/locales/vi.json?v=1', mounts)).toBe(
      path.join(content, 'locales', 'vi.json'),
    );
  });

  it('refuses paths that leave the folder', () => {
    expect(resolveMounted('/content/../secrets.json', mounts)).toBeNull();
    expect(resolveMounted('/content/%2e%2e/secrets.json', mounts)).toBeNull();
  });

  it('serves only known file types', () => {
    expect(resolveMounted('/content/sellers.yaml', mounts)).toBeNull();
  });

  it('ignores mounts without a folder and other paths', () => {
    expect(resolveMounted('/assets/art/bg_market.png', mounts)).toBeNull();
    expect(resolveMounted('/api/me', mounts)).toBeNull();
  });
});
