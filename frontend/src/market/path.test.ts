import { describe, expect, it } from 'vitest';
import { clampToFloor, floorAtY, planPath, positionPoint, stairsEndAt, stallAt } from './path';

const layout = {
  floors: [
    { id: 'ground', feetY: 144, xMin: 6, xMax: 254 },
    { id: 'upper', feetY: 82, xMin: 6, xMax: 316 },
  ],
  stairs: [
    {
      id: 'main-stairs',
      bottom: { floor: 'ground', x: 252 },
      top: { floor: 'upper', x: 312 },
      lengthPx: 90,
    },
  ],
  entrance: { floor: 'ground', x: 8 },
  stalls: [
    {
      id: 'co-ba-veg',
      sellerId: 'co-ba',
      floor: 'upper',
      xMin: 6,
      xMax: 78,
      standX: 42,
      location: 'INDOOR',
      items: ['water-spinach'],
    },
    {
      id: 'ba-tu-beef',
      sellerId: 'ba-tu',
      floor: 'ground',
      xMin: 6,
      xMax: 78,
      standX: 42,
      location: 'STREET_SIDE',
      items: ['beef'],
    },
  ],
};

describe('market paths', () => {
  it('walks straight along one floor', () => {
    expect(planPath(layout, { floor: 'ground', x: 8 }, { floor: 'ground', x: 42 })).toEqual([
      { x: 42, y: 144 },
    ]);
  });

  it('takes the stairs up and down between floors', () => {
    expect(planPath(layout, { floor: 'ground', x: 8 }, { floor: 'upper', x: 42 })).toEqual([
      { x: 252, y: 144 },
      { x: 312, y: 82 },
      { x: 42, y: 82 },
    ]);
    expect(planPath(layout, { floor: 'upper', x: 42 }, { floor: 'ground', x: 42 })).toEqual([
      { x: 312, y: 82 },
      { x: 252, y: 144 },
      { x: 42, y: 144 },
    ]);
  });

  it('keeps targets on the walkable floor', () => {
    expect(clampToFloor(layout, { floor: 'ground', x: 300 })).toEqual({ floor: 'ground', x: 254 });
    expect(clampToFloor(layout, { floor: 'upper', x: 0 })).toEqual({ floor: 'upper', x: 6 });
    expect(planPath(layout, { floor: 'ground', x: 8 }, { floor: 'ground', x: 400 })).toEqual([
      { x: 254, y: 144 },
    ]);
  });

  it('starts at the entrance or in front of the last stall', () => {
    expect(positionPoint(layout, 'entrance')).toEqual({ floor: 'ground', x: 8 });
    expect(positionPoint(layout, 'co-ba-veg')).toEqual({ floor: 'upper', x: 42 });
  });

  it('reads the floor from the height of a click', () => {
    expect(floorAtY(layout, 30)).toBe('upper');
    expect(floorAtY(layout, 86)).toBe('upper');
    expect(floorAtY(layout, 100)).toBe('ground');
    expect(floorAtY(layout, 175)).toBe('ground');
  });

  it('knows which stall the player stands at', () => {
    expect(stallAt(layout, { floor: 'ground', x: 42 })?.id).toBe('ba-tu-beef');
    expect(stallAt(layout, { floor: 'upper', x: 78 })?.id).toBe('co-ba-veg');
    expect(stallAt(layout, { floor: 'ground', x: 120 })).toBeUndefined();
  });

  it('offers the stairs only at their ends', () => {
    expect(stairsEndAt(layout, { floor: 'ground', x: 250 })?.goesUp).toBe(true);
    expect(stairsEndAt(layout, { floor: 'upper', x: 312 })?.goesUp).toBe(false);
    expect(stairsEndAt(layout, { floor: 'ground', x: 200 })).toBeUndefined();
  });
});
