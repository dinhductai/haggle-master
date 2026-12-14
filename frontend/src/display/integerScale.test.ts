import { describe, expect, it } from 'vitest';
import { integerScale } from './integerScale';

describe('integerScale', () => {
  it.each([
    // [available width, available height, expected] for a 320x180 base
    [1280, 720, 4],
    [1920, 1080, 6],
    [1366, 768, 4],
    [2560, 1440, 8],
    [320, 180, 1],
  ])('fits 320x180 into %ix%i at %ix', (width, height, expected) => {
    expect(integerScale(width, height, 320, 180)).toBe(expected);
  });

  it('is limited by the tighter dimension', () => {
    expect(integerScale(1920, 400, 320, 180)).toBe(2);
    expect(integerScale(700, 1080, 320, 180)).toBe(2);
  });

  it('rounds down just below the next whole scale', () => {
    expect(integerScale(1279, 720, 320, 180)).toBe(3);
  });

  it('never returns less than 1 for a small or empty area', () => {
    expect(integerScale(200, 100, 320, 180)).toBe(1);
    expect(integerScale(0, 0, 320, 180)).toBe(1);
  });

  it('rejects a non-positive base resolution', () => {
    expect(() => integerScale(1280, 720, 0, 180)).toThrow(RangeError);
  });
});
