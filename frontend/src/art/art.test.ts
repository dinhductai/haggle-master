import { describe, expect, it } from 'vitest';
import { artFiles, feetOrigin, frameIndex, type ArtManifest } from './art';

const manifest: ArtManifest = {
  sheets: {
    kid: {
      file: 'kid.png',
      frameWidth: 25,
      frameHeight: 32,
      anchorX: 11,
      anchorY: 32,
      frames: ['idle', 'walk0', 'walk1'],
    },
    'sellers/ba-tu': {
      file: 'sellers/ba-tu.png',
      frameWidth: 25,
      frameHeight: 30,
      anchorX: 16,
      anchorY: 30,
      frames: ['idle'],
    },
  },
  layers: { 'market-back': { file: 'market-back.png', width: 320, height: 180 } },
  market: { sellerFeetAboveFloor: 9 },
  court: {
    scale: 2,
    judge: { x: 80, feetY: 41 },
    kid: { x: 24, feetY: 62 },
    seller: { x: 136, feetY: 62 },
    cats: { feetY: 23, xs: [8] },
  },
};

describe('art manifest', () => {
  it('lists layers as images and sheets with their frame size', () => {
    expect(artFiles(manifest)).toEqual({
      images: [{ key: 'market-back', url: '/assets/art/game/market-back.png' }],
      sheets: [
        { key: 'kid', url: '/assets/art/game/kid.png', frameWidth: 25, frameHeight: 32 },
        {
          key: 'sellers/ba-tu',
          url: '/assets/art/game/sellers/ba-tu.png',
          frameWidth: 25,
          frameHeight: 30,
        },
      ],
    });
  });

  it('finds frames by name and fails on unknown ones', () => {
    expect(frameIndex(manifest, 'kid', 'walk1')).toBe(2);
    expect(() => frameIndex(manifest, 'kid', 'fly')).toThrow('No frame fly in sheet kid');
    expect(() => frameIndex(manifest, 'dog', 'idle')).toThrow('No frame idle in sheet dog');
  });

  it('puts the origin at the feet', () => {
    expect(feetOrigin(manifest.sheets.kid!)).toEqual({ x: 11 / 25, y: 1 });
    expect(feetOrigin(manifest.sheets.kid!, true)).toEqual({ x: 14 / 25, y: 1 });
  });
});
