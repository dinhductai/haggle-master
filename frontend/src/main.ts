import Phaser from 'phaser';
import { app, applySound, createApi } from './app';
import { Sfx } from './audio/sfx';
import { integerScale } from './display/integerScale';
import { setLocale } from './i18n/i18n';
import { BootScene } from './scenes/BootScene';
import { CourtScene } from './scenes/CourtScene';
import { HomeScene } from './scenes/HomeScene';
import { LanguageScene } from './scenes/LanguageScene';
import { MarketScene } from './scenes/MarketScene';
import { PiggyScene } from './scenes/PiggyScene';
import { ResultScene } from './scenes/ResultScene';
import { TitleScene } from './scenes/TitleScene';
import { browserLocale, loadSettings, savedLocale } from './state/settings';
import { Overlay } from './ui/overlay';

/** Logical resolution of the pixel art; the canvas is scaled by whole numbers only. */
const GAME_WIDTH = 320;
const GAME_HEIGHT = 180;

const fitZoom = (): number =>
  integerScale(window.innerWidth, window.innerHeight, GAME_WIDTH, GAME_HEIGHT);

// A saved language wins; on the first visit LanguageScene asks, preselecting the browser's.
setLocale(savedLocale(localStorage) ?? browserLocale(navigator.languages));
app.settings = loadSettings(localStorage);
app.sfx = new Sfx(() => app.settings);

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
  scene: [
    BootScene,
    LanguageScene,
    TitleScene,
    HomeScene,
    MarketScene,
    CourtScene,
    ResultScene,
    PiggyScene,
  ],
});

app.game = game;
applySound(app.settings);

const applyZoom = (): void => {
  const zoom = fitZoom();
  game.scale.setZoom(zoom);
  app.overlay.setZoom(zoom);
};
applyZoom();
window.addEventListener('resize', applyZoom);
