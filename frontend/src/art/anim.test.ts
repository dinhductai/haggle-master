import { describe, expect, it } from 'vitest';
import { animFrame } from './anim';

const seller = {
  frames: ['idle', 'crossed', 'point', 'laugh', 'breathe', 'call0', 'call1', 'point-shake'],
};
const oldSeller = { frames: ['idle', 'crossed', 'point', 'laugh'] };

describe('animFrame', () => {
  it('breathes in after a long still moment, then out again', () => {
    expect(animFrame(seller, 'idle', 0)).toBe('idle');
    expect(animFrame(seller, 'idle', 1099)).toBe('idle');
    expect(animFrame(seller, 'idle', 1100)).toBe('breathe');
    expect(animFrame(seller, 'idle', 1800)).toBe('idle');
  });

  it('shifts the loop by the offset so neighbours do not move together', () => {
    expect(animFrame(seller, 'idle', 0, 1200)).toBe('breathe');
  });

  it('walks through the four steps of the kid', () => {
    const kid = { frames: ['idle', 'walk0', 'walk1', 'walk2', 'walk3'] };
    expect([0, 125, 250, 375, 500].map((t) => animFrame(kid, 'walk', t))).toEqual([
      'walk0',
      'walk1',
      'walk2',
      'walk3',
      'walk0',
    ]);
  });

  it('keeps a pose without a loop on its own frame', () => {
    expect(animFrame(seller, 'crossed', 5000)).toBe('crossed');
  });

  it('stands still on art drawn before the second frames', () => {
    expect(animFrame(oldSeller, 'idle', 1500)).toBe('idle');
    expect(animFrame(oldSeller, 'point', 150)).toBe('point');
    expect(animFrame(oldSeller, 'call', 400)).toBe('idle');
  });

  it('copes with a clock before zero', () => {
    expect(animFrame(seller, 'point', -10)).toBe('point-shake');
  });
});
