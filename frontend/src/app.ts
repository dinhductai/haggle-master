import type Phaser from 'phaser';
import { Api } from './api/api';
import type { Sfx } from './audio/sfx';
import type { MemeManifest } from './court/memes';
import type { Settings } from './state/settings';
import { Overlay } from './ui/overlay';

/** Services every scene shares, created once in main.ts. */
export interface App {
  api: Api;
  overlay: Overlay;
  game: Phaser.Game;
  settings: Settings;
  sfx: Sfx;
  memes: MemeManifest;
}

export const app = {} as App;

export function createApi(): Api {
  return new Api({
    fetch: fetch.bind(window),
    cookies: () => document.cookie,
  });
}

/** Puts volume and mute into effect. */
export function applySound(settings: Settings): void {
  app.game.sound.volume = settings.volume / 100;
  app.game.sound.mute = settings.muted;
  app.sfx.refresh();
}
