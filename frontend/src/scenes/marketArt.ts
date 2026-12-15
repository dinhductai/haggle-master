import type Phaser from 'phaser';
import { feetOrigin, frameIndex, type ArtManifest } from '../art/art';
import type { MarketLayout } from '../state/layout';

/** Market background with every seller standing behind their counter. */
export function drawMarket(scene: Phaser.Scene, art: ArtManifest, layout: MarketLayout): void {
  scene.add.image(0, 0, 'market-back').setOrigin(0);
  for (const stall of layout.stalls) {
    const sheetKey = `sellers/${stall.sellerId}`;
    const sheet = art.sheets[sheetKey];
    const floor = layout.floors.find((f) => f.id === stall.floor);
    if (!sheet || !floor) continue;
    const origin = feetOrigin(sheet);
    scene.add
      .sprite(
        Math.floor((stall.xMin + stall.xMax) / 2),
        floor.feetY - art.market.sellerFeetAboveFloor + 1,
        sheetKey,
        frameIndex(art, sheetKey, 'idle'),
      )
      .setOrigin(origin.x, origin.y);
  }
  scene.add.image(0, 0, 'market-front').setOrigin(0);
}
