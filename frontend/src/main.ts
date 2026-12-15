import Phaser from 'phaser';
import { app, createApi } from './app';
import { integerScale } from './display/integerScale';
import { setLocale } from './i18n/i18n';
import { BootScene } from './scenes/BootScene';
import { TitleScene } from './scenes/TitleScene';
import { Overlay } from './ui/overlay';

/** Logical resolution of the pixel art; the canvas is scaled by whole numbers only. */
const GAME_WIDTH = 320;
const GAME_HEIGHT = 180;

const fitZoom = (): number =>
  integerScale(window.innerWidth, window.innerHeight, GAME_WIDTH, GAME_HEIGHT);

// Language selection (LanguageScene + localStorage) arrives in F2-02; Vietnamese until then.
setLocale('vi');

const stage = document.getElementById('stage');
if (!stage) {
  throw new Error('index.html has no #stage');
}
app.api = createApi();
app.overlay = new Overlay(stage);

const game = new Phaser.Game({
  type: Phaser.AUTO,
  parent: stage,
  width: GAME_WIDTH,
  height: GAME_HEIGHT,
  pixelArt: true,
  backgroundColor: '#1a1423',
  scale: {
    mode: Phaser.Scale.NONE,
    zoom: fitZoom(),
  },
  scene: [BootScene, TitleScene],
});

const applyZoom = (): void => {
  const zoom = fitZoom();
  game.scale.setZoom(zoom);
  app.overlay.setZoom(zoom);
};
applyZoom();
window.addEventListener('resize', applyZoom);
