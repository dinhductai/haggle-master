import Phaser from 'phaser';
import { animFrame } from '../art/anim';
import { frameIndex, type ArtManifest } from '../art/art';
import type { DayView } from '../api/types';
import { marketLight } from '../market/light';
import type { MarketLayout } from '../state/layout';
import { DEPTH } from './marketArt';

type Stall = MarketLayout['stalls'][number];

const COUNTER_TOP = 30; // goods sit 19-30 px above the floor line
const COUNTER_BOTTOM = 19;

function feetY(layout: MarketLayout, stall: Stall): number {
  return layout.floors.find((f) => f.id === stall.floor)?.feetY ?? 0;
}

/**
 * Draws what DayView says about the day (docs/06-frontend.md, MarketScene): light by time of day,
 * rain or a wet sheen, flies, wilted veg, cloudy fish eyes, roadside dust and, with Sharp Eye,
 * a blinking frame round stalls with signs. Random motion uses a generator seeded by the day.
 */
export function drawDayEffects(
  scene: Phaser.Scene,
  layout: MarketLayout,
  day: DayView,
  sharpEye: boolean,
): void {
  const rnd = new Phaser.Math.RandomDataGenerator([day.dayId]);
  const { width, height } = scene.scale;

  const light = marketLight(day.clock, day.weather);
  scene.add
    .rectangle(0, 0, width, height, light.colour, light.alpha)
    .setOrigin(0)
    .setDepth(DEPTH.tint);

  if (day.weather === 'RAINY') drawRain(scene, rnd);
  if (day.weather === 'HUMID') {
    for (const floor of layout.floors) {
      const sheen = scene.add
        .rectangle(floor.xMin, floor.feetY + 1, floor.xMax - floor.xMin, 2, 0xffffff, 0.25)
        .setOrigin(0)
        .setDepth(DEPTH.goods);
      scene.tweens.add({ targets: sheen, alpha: 0.08, duration: 1400, yoyo: true, repeat: -1 });
    }
  }

  for (const view of day.stalls) {
    const stall = layout.stalls.find((s) => s.id === view.stallId);
    if (!stall) continue;
    const floorY = feetY(layout, stall);
    const goods = (colour: number) =>
      scene.add
        .rectangle(
          stall.xMin + 2,
          floorY - COUNTER_TOP,
          stall.xMax - stall.xMin - 4,
          COUNTER_TOP - COUNTER_BOTTOM,
          colour,
          0.35,
        )
        .setOrigin(0)
        .setDepth(DEPTH.goods);
    if (view.flags.includes('WILTED_VEG')) goods(0x8a7a3a);
    if (view.flags.includes('CLOUDY_FISH_EYES')) goods(0xb0b8c0);
    if (view.flags.includes('FLIES')) drawFlies(scene, rnd, stall, floorY);
    if (view.location === 'STREET_SIDE') drawDust(scene, rnd, stall, floorY);
    if (sharpEye && view.flags.length > 0) {
      const frame = scene.add
        .rectangle(stall.xMin, floorY - 48, stall.xMax - stall.xMin, 48)
        .setOrigin(0)
        .setStrokeStyle(1, 0xf6d35a)
        .setDepth(DEPTH.goods);
      scene.tweens.add({ targets: frame, alpha: 0.2, duration: 500, yoyo: true, repeat: -1 });
    }
  }
}

const BIKE_EVERY = 9000; // ms between motorbikes
const BIKE_RIDE = 4200; // ms to cross the screen

/**
 * A motorbike rides along the road every few seconds, alternating direction, and leaves a trail of
 * dust. Skipped on art drawn before the motorbike sprite existed.
 */
export function drawTraffic(scene: Phaser.Scene, art: ArtManifest): void {
  const sheet = art.sheets.motorbike;
  const roadY = art.market.roadY;
  if (!sheet || roadY === undefined) return;
  const { width } = scene.scale;
  const margin = sheet.frameWidth;
  const bike = scene.add
    .sprite(-margin, roadY + 1, 'motorbike', frameIndex(art, 'motorbike', 'ride0'))
    .setOrigin(sheet.anchorX / sheet.frameWidth, 1)
    .setDepth(DEPTH.traffic)
    .setVisible(false);
  let rightwards = true;
  let lastPuff = 0;
  const ride = (): void => {
    bike.setVisible(true).setFlipX(!rightwards);
    bike.x = rightwards ? -margin : width + margin;
    scene.tweens.add({
      targets: bike,
      x: rightwards ? width + margin : -margin,
      duration: BIKE_RIDE,
      onUpdate: () => {
        bike.setFrame(frameIndex(art, 'motorbike', animFrame(sheet, 'ride', scene.time.now)));
        if (scene.time.now - lastPuff > 90) {
          lastPuff = scene.time.now;
          puff(scene, bike.x - (rightwards ? 14 : -14), roadY - 2, rightwards ? -1 : 1);
        }
      },
      onComplete: () => {
        bike.setVisible(false);
        rightwards = !rightwards;
      },
    });
  };
  scene.time.addEvent({
    delay: BIKE_EVERY,
    loop: true,
    startAt: BIKE_EVERY - 1500,
    callback: ride,
  });
}

function puff(scene: Phaser.Scene, x: number, y: number, drift: number): void {
  const dust = scene.add.circle(x, y, 1.5, 0xe2cfa6, 0.7).setDepth(DEPTH.traffic);
  scene.tweens.add({
    targets: dust,
    x: x + drift * 10,
    y: y - 8,
    scale: 3,
    alpha: 0,
    duration: 900,
    onComplete: () => dust.destroy(),
  });
}

function drawRain(scene: Phaser.Scene, rnd: Phaser.Math.RandomDataGenerator): void {
  const { width, height } = scene.scale;
  const drops = Array.from({ length: 70 }, () =>
    scene.add
      .rectangle(rnd.between(0, width), rnd.between(0, height), 1, 4, 0xa8c8e0, 0.6)
      .setDepth(DEPTH.weather),
  );
  scene.events.on(Phaser.Scenes.Events.UPDATE, (_time: number, delta: number) => {
    for (const drop of drops) {
      drop.y += delta * 0.2;
      drop.x -= delta * 0.03;
      if (drop.y > height) {
        drop.y = -4;
        drop.x = rnd.between(0, width + 20);
      }
    }
  });
}

function drawFlies(
  scene: Phaser.Scene,
  rnd: Phaser.Math.RandomDataGenerator,
  stall: Stall,
  floorY: number,
): void {
  const centreX = (stall.xMin + stall.xMax) / 2;
  const centreY = floorY - 30;
  const flies = Array.from({ length: 5 }, () => ({
    dot: scene.add.rectangle(centreX, centreY, 1, 1, 0x2a1d18).setDepth(DEPTH.flies),
    phase: rnd.realInRange(0, Math.PI * 2),
    speed: rnd.realInRange(0.002, 0.005),
    radius: rnd.between(8, 24),
  }));
  scene.events.on(Phaser.Scenes.Events.UPDATE, (time: number) => {
    for (const fly of flies) {
      const angle = fly.phase + time * fly.speed;
      fly.dot.setPosition(
        Math.round(centreX + Math.cos(angle) * fly.radius),
        Math.round(centreY + Math.sin(angle * 1.7) * 6),
      );
    }
  });
}

function drawDust(
  scene: Phaser.Scene,
  rnd: Phaser.Math.RandomDataGenerator,
  stall: Stall,
  floorY: number,
): void {
  scene.time.addEvent({
    delay: 3500,
    loop: true,
    callback: () => {
      for (let i = 0; i < 4; i += 1) {
        const puff = scene.add
          .circle(stall.xMin + rnd.between(4, 40), floorY + 6, 2, 0xe2cfa6, 0.8)
          .setDepth(DEPTH.weather);
        scene.tweens.add({
          targets: puff,
          y: floorY - rnd.between(10, 24),
          x: puff.x + rnd.between(6, 20),
          scale: 3,
          alpha: 0,
          duration: 1600,
          onComplete: () => puff.destroy(),
        });
      }
    },
  });
}
