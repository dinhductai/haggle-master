import type Phaser from 'phaser';
import { feetOrigin, frameIndex, type ArtManifest } from '../art/art';
import type { MarketLayout } from '../state/layout';

/** Drawing order in the market, back to front. */
export const DEPTH = {
  back: 0,
  sellers: 1,
  front: 2,
  goods: 3,
  flies: 4,
  player: 5,
  traffic: 6,
  tint: 7,
  weather: 8,
} as const;

/**
 * Market background with every seller behind their counter. `banned` sellers stand with crossed
 * arms. Returns the seller sprites by stall id.
 */
export function drawMarket(
  scene: Phaser.Scene,
  art: ArtManifest,
  layout: MarketLayout,
  banned: ReadonlySet<string> = new Set(),
): Map<string, Phaser.GameObjects.Sprite> {
  const sellers = new Map<string, Phaser.GameObjects.Sprite>();
  scene.add.image(0, 0, 'market-back').setOrigin(0).setDepth(DEPTH.back);
  for (const stall of layout.stalls) {
    const sheetKey = `sellers/${stall.sellerId}`;
    const sheet = art.sheets[sheetKey];
    const floor = layout.floors.find((f) => f.id === stall.floor);
    if (!sheet || !floor) continue;
    const origin = feetOrigin(sheet);
    const frame = banned.has(stall.id) ? 'crossed' : 'idle';
    const sprite = scene.add
      .sprite(
        Math.floor((stall.xMin + stall.xMax) / 2),
        floor.feetY - art.market.sellerFeetAboveFloor + 1,
        sheetKey,
        frameIndex(art, sheetKey, frame),
      )
      .setOrigin(origin.x, origin.y)
      .setDepth(DEPTH.sellers);
    sellers.set(stall.id, sprite);
  }
  scene.add.image(0, 0, 'market-front').setOrigin(0).setDepth(DEPTH.front);
  return sellers;
}
