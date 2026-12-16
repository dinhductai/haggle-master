import { describe, expect, it } from 'vitest';
import { marketLight } from './light';

const at = (hh: number, mm = 0): number => hh * 60 + mm;

describe('marketLight', () => {
  it('follows the clock from dawn to dark', () => {
    expect(marketLight(at(6, 30), 'HUMID')).toEqual({ colour: 0xffc0a0, alpha: 0.12 });
    expect(marketLight(at(8), 'HUMID')).toEqual({ colour: 0xfff2b0, alpha: 0.06 });
    expect(marketLight(at(16, 30), 'HUMID')).toEqual({ colour: 0xff9a40, alpha: 0.12 });
    expect(marketLight(at(17, 45), 'HUMID')).toEqual({ colour: 0xff6a30, alpha: 0.18 });
    expect(marketLight(at(18, 40), 'HUMID')).toEqual({ colour: 0x2a2a6a, alpha: 0.3 });
  });

  it('greys the light when it rains', () => {
    expect(marketLight(at(8), 'RAINY')).toEqual({ colour: 0x5a6a80, alpha: 0.16 });
  });

  it('makes the sun harsher on a sunny day, but not before sunrise or after dark', () => {
    expect(marketLight(at(16, 30), 'SUNNY').alpha).toBeCloseTo(0.18);
    expect(marketLight(at(6, 30), 'SUNNY').alpha).toBeCloseTo(0.12);
    expect(marketLight(at(18, 40), 'SUNNY').alpha).toBeCloseTo(0.3);
  });
});
