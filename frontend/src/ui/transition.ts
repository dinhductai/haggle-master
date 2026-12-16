import Phaser from 'phaser';
import { app } from '../app';

/** Length of a fade between screens, out and in, in ms. */
export const FADE_MS = 220;
const BLACK = 0x1a1414;

const leaving = new WeakSet<Phaser.Scene>();

/**
 * Fades the scene and its interface to dark, then starts the next scene (F4-06). A second call
 * while the fade runs is ignored, so a double click does not start the next scene twice.
 */
export function goTo(scene: Phaser.Scene, key: string, data?: object): void {
  if (leaving.has(scene)) return;
  leaving.add(scene);
  app.overlay.root.classList.add('fading');
  const camera = scene.cameras.main;
  camera.once(Phaser.Cameras.Scene2D.Events.FADE_OUT_COMPLETE, () => {
    leaving.delete(scene);
    scene.scene.start(key, data);
  });
  camera.fadeOut(FADE_MS, (BLACK >> 16) & 0xff, (BLACK >> 8) & 0xff, BLACK & 0xff);
}

/** Brings a freshly started scene and its interface up from dark. */
export function fadeIn(scene: Phaser.Scene): void {
  const camera = scene.cameras.main;
  camera.fadeIn(FADE_MS, (BLACK >> 16) & 0xff, (BLACK >> 8) & 0xff, BLACK & 0xff);
  app.overlay.root.classList.remove('fading');
}
