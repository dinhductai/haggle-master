import { describe, expect, it } from 'vitest';
import { Walker } from './walker';

describe('Walker', () => {
  it('moves at its speed and turns to face where it goes', () => {
    const walker = new Walker({ x: 100, y: 144 }, 50);
    walker.walkTo([{ x: 0, y: 144 }]);

    expect(walker.step(1)).toBe(false);
    expect(walker.position).toEqual({ x: 50, y: 144 });
    expect(walker.facing).toBe(-1);
    expect(walker.walking).toBe(true);
  });

  it('carries leftover distance across waypoints and reports arrival once', () => {
    const walker = new Walker({ x: 0, y: 144 }, 100);
    walker.walkTo([
      { x: 30, y: 144 },
      { x: 30, y: 104 },
      { x: 60, y: 104 },
    ]);

    expect(walker.step(0.5)).toBe(false);
    expect(walker.position).toEqual({ x: 30, y: 124 });
    expect(walker.step(0.5)).toBe(true);
    expect(walker.position).toEqual({ x: 60, y: 104 });
    expect(walker.walking).toBe(false);
    expect(walker.step(1)).toBe(false);
  });

  it('stops where it is', () => {
    const walker = new Walker({ x: 0, y: 0 }, 10);
    walker.walkTo([{ x: 100, y: 0 }]);
    walker.step(1);
    walker.stop();
    walker.step(1);

    expect(walker.position).toEqual({ x: 10, y: 0 });
  });
});
