import { describe, expect, it } from 'vitest';
import { fitFontSize } from './fit';

describe('fitFontSize', () => {
  it('keeps short texts at the normal size', () => {
    expect(fitFontSize('Con mở hàng cho cô nè, bớt chút lấy hên', 375, 21)).toBe(21);
  });

  it('shrinks long texts to fit one line', () => {
    const text = "I'm your first customer, Auntie, a little off for luck";
    const size = fitFontSize(text, 375, 21);
    expect(size).toBe(16);
    expect(text.length * 0.43 * size).toBeLessThanOrEqual(375);
  });
});
