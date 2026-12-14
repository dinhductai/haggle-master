import Phaser from 'phaser';

/** Logical resolution of the pixel art; the canvas is scaled by whole numbers only. */
const GAME_WIDTH = 320;
const GAME_HEIGHT = 180;

new Phaser.Game({
  type: Phaser.AUTO,
  parent: 'game',
  width: GAME_WIDTH,
  height: GAME_HEIGHT,
  pixelArt: true,
  backgroundColor: '#1a1423',
});
