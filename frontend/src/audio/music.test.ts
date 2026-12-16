import { describe, expect, it } from 'vitest';
import { DEFAULT_SETTINGS } from '../state/settings';
import { ambienceGain, footfall, JINGLES, pitch, soundRandom } from './music';

describe('pitch', () => {
  it('is 440 Hz at A4 and doubles an octave up', () => {
    expect(pitch(0)).toBe(440);
    expect(pitch(12)).toBeCloseTo(880);
  });
});

describe('JINGLES', () => {
  it('rises when mom is pleased and sags when she is not', () => {
    const hz = (tune: readonly { hz: number }[]) => tune.map((n) => n.hz);
    const win = hz(JINGLES.win);
    const lose = hz(JINGLES.lose);
    expect(win).toEqual([...win].sort((a, b) => a - b));
    expect(lose).toEqual([...lose].sort((a, b) => b - a));
  });

  it('plays its notes one after another', () => {
    for (const tune of Object.values(JINGLES)) {
      tune.slice(1).forEach((note, i) => {
        const before = tune[i]!;
        expect(note.at).toBeCloseTo(before.at + before.seconds);
      });
    }
  });
});

describe('ambienceGain', () => {
  it('follows the volume and goes silent when muted', () => {
    expect(ambienceGain({ ...DEFAULT_SETTINGS, volume: 100 })).toBeCloseTo(0.04);
    expect(ambienceGain({ ...DEFAULT_SETTINGS, volume: 50 })).toBeCloseTo(0.02);
    expect(ambienceGain({ ...DEFAULT_SETTINGS, volume: 100, muted: true })).toBe(0);
  });
});

describe('footfall', () => {
  it('sounds once when a foot lands', () => {
    expect(footfall('walk3', 'walk0')).toBe(true);
    expect(footfall('walk1', 'walk2')).toBe(true);
    expect(footfall('walk0', 'walk0')).toBe(false);
    expect(footfall('walk0', 'walk1')).toBe(false);
    expect(footfall('walk3', 'idle')).toBe(false);
  });
});

describe('soundRandom', () => {
  it('gives the same spread numbers in [0, 1) for the same seed', () => {
    const a = soundRandom(7);
    const b = soundRandom(7);
    const values = Array.from({ length: 1000 }, () => a());
    expect(values.slice(0, 5)).toEqual(Array.from({ length: 5 }, () => b()));
    expect(Math.min(...values)).toBeGreaterThanOrEqual(0);
    expect(Math.max(...values)).toBeLessThan(1);
    const mean = values.reduce((s, v) => s + v, 0) / values.length;
    expect(mean).toBeGreaterThan(0.45);
    expect(mean).toBeLessThan(0.55);
  });
});
