import './fonts.css';
import './ui.css';

/** The interface board matches the 1280x720 mockups: four board pixels per game pixel. */
export const UI_WIDTH = 1280;
export const UI_HEIGHT = 720;
const BOARD_PIXELS_PER_GAME_PIXEL = 4;

/** CSS scale of the board for a canvas zoom, so both line up pixel for pixel. */
export function overlayScale(zoom: number): number {
  return zoom / BOARD_PIXELS_PER_GAME_PIXEL;
}

/** The HTML layer laid over the canvas; scenes put their screens in it. */
export class Overlay {
  readonly root: HTMLElement;

  constructor(stage: HTMLElement) {
    this.root = document.createElement('div');
    this.root.id = 'ui';
    stage.appendChild(this.root);
  }

  setZoom(zoom: number): void {
    this.root.style.transform = `scale(${overlayScale(zoom)})`;
  }

  /** Replaces whatever the previous screen showed. */
  show(...elements: HTMLElement[]): void {
    this.root.replaceChildren(...elements);
  }

  clear(): void {
    this.root.replaceChildren();
  }
}
