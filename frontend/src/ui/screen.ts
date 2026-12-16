import type Phaser from 'phaser';
import { app } from '../app';
import { onLocaleChange } from '../i18n/i18n';
import { fadeIn } from './transition';

/**
 * Shows a scene's interface and draws it again whenever the language changes, so every text
 * switches at once. Stops when the scene shuts down. Returns a function to redraw on demand.
 */
export function showScreen(scene: Phaser.Scene, render: () => HTMLElement[]): () => void {
  const draw = (): void => app.overlay.show(...render());
  draw();
  fadeIn(scene);
  const stop = onLocaleChange(draw);
  scene.events.once('shutdown', () => {
    stop();
    app.overlay.clear();
  });
  return draw;
}
