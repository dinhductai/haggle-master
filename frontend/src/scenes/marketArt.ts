import Phaser from 'phaser';
import { animFrame } from '../art/anim';
import { feetOrigin, frameIndex, type ArtManifest } from '../art/art';
import type { MarketLayout } from '../state/layout';

/** Drawing order in the market, back to front. */
export const DEPTH = {
  back: 0,
  sellers: 1,
  front: 2,
  goods: 3,
  shoppers: 4,
  flies: 5,
  player: 6,
  traffic: 7,
  tint: 8,
  weather: 9,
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

const SHOPPER_OFFSET = 700; // ms between shoppers' breaths

/**
 * Shoppers standing in the aisles, breathing out of step (F4-07). They are scenery: the kid walks
 * in front of them and nothing on the server knows they exist.
 */
export function drawShoppers(scene: Phaser.Scene, art: ArtManifest): void {
  const shoppers = (art.market.shoppers ?? []).flatMap((shopper, i) => {
    const sheet = art.sheets[shopper.sheet];
    if (!sheet) return [];
    const origin = feetOrigin(sheet, shopper.flip);
    const sprite = scene.add
      .sprite(shopper.x, shopper.feetY + 1, shopper.sheet, frameIndex(art, shopper.sheet, 'idle'))
      .setOrigin(origin.x, origin.y)
      .setFlipX(shopper.flip)
      .setDepth(DEPTH.shoppers);
    return [{ sprite, sheet, key: shopper.sheet, offset: i * SHOPPER_OFFSET }];
  });
  if (shoppers.length === 0) return;
  scene.events.on(Phaser.Scenes.Events.UPDATE, (time: number) => {
    for (const { sprite, sheet, key, offset } of shoppers) {
      sprite.setFrame(frameIndex(art, key, animFrame(sheet, 'idle', time, offset)));
    }
  });
}
