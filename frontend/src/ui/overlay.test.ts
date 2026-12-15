import { describe, expect, it } from 'vitest';
import { integerScale } from '../display/integerScale';
import { overlayScale, UI_HEIGHT, UI_WIDTH } from './overlay';

describe('overlayScale', () => {
  it('lays the 1280x720 board exactly over the canvas at every zoom', () => {
    for (const [width, height] of [
      [1280, 720],
      [1920, 1080],
      [1500, 900],
    ] as const) {
      const zoom = integerScale(width, height, 320, 180);
      expect(UI_WIDTH * overlayScale(zoom)).toBe(320 * zoom);
      expect(UI_HEIGHT * overlayScale(zoom)).toBe(180 * zoom);
    }
  });

  it('is one to one at the default zoom of 4', () => {
    expect(overlayScale(4)).toBe(1);
    expect(overlayScale(6)).toBe(1.5);
  });
});
