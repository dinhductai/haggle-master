import Phaser from 'phaser';
import { integerScale } from './display/integerScale';
import { setLocale } from './i18n/i18n';
import { TitleScene } from './scenes/TitleScene';

/** Logical resolution of the pixel art; the canvas is scaled by whole numbers only. */
const GAME_WIDTH = 320;
const GAME_HEIGHT = 180;

const fitZoom = (): number =>
  integerScale(window.innerWidth, window.innerHeight, GAME_WIDTH, GAME_HEIGHT);

// Language selection (LanguageScene + localStorage) arrives in M2; Vietnamese until then.
setLocale('vi');

const game = new Phaser.Game({
  type: Phaser.AUTO,
  parent: 'game',
  width: GAME_WIDTH,
  height: GAME_HEIGHT,
  pixelArt: true,
  backgroundColor: '#1a1423',
  scale: {
    mode: Phaser.Scale.NONE,
    zoom: fitZoom(),
  },
  scene: [TitleScene],
});

window.addEventListener('resize', () => game.scale.setZoom(fitZoom()));
