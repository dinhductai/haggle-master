import type { FloorPoint, MarketLayout } from '../state/layout';

/** A point on screen, in game pixels; y is where the feet are. */
export interface ScreenPoint {
  x: number;
  y: number;
}

type Layout = Pick<MarketLayout, 'floors' | 'stairs' | 'stalls' | 'entrance'>;
type Stall = MarketLayout['stalls'][number];

function floorOf(layout: Layout, id: string) {
  const floor = layout.floors.find((f) => f.id === id);
  if (!floor) throw new Error(`No floor ${id}`);
  return floor;
}

export function toScreen(layout: Layout, point: FloorPoint): ScreenPoint {
  return { x: point.x, y: floorOf(layout, point.floor).feetY };
}

/** Keeps x on the walkable part of its floor. */
export function clampToFloor(layout: Layout, point: FloorPoint): FloorPoint {
  const floor = floorOf(layout, point.floor);
  return { floor: point.floor, x: Math.min(floor.xMax, Math.max(floor.xMin, point.x)) };
}

/** Where the player stands: the entrance, or in front of the stall named by DayView.position. */
export function positionPoint(layout: Layout, position: string): FloorPoint {
  const stall = layout.stalls.find((s) => s.id === position);
  return stall ? { floor: stall.floor, x: stall.standX } : { ...layout.entrance };
}

/**
 * The floor a click at height y means: the highest floor whose walking line is at most a few pixels
 * above the click, so clicking on a stall or the slab under it picks that stall's floor.
 */
export function floorAtY(layout: Layout, y: number): string {
  const sorted = [...layout.floors].sort((a, b) => a.feetY - b.feetY);
  const floor = sorted.find((f) => f.feetY >= y - 6) ?? sorted[sorted.length - 1];
  if (!floor) throw new Error('The layout has no floors');
  return floor.id;
}

/** The stall whose front the point is in, if any. */
export function stallAt(layout: Layout, point: FloorPoint): Stall | undefined {
  return layout.stalls.find(
    (s) => s.floor === point.floor && point.x >= s.xMin && point.x <= s.xMax,
  );
}

/**
 * Points to walk through from one place to another, the target last. Changing floors goes
 * through the stairs that join the two floors. Only for drawing: the server times every walk.
 */
export function planPath(layout: Layout, from: FloorPoint, to: FloorPoint): ScreenPoint[] {
  const target = clampToFloor(layout, to);
  if (from.floor === target.floor) return [toScreen(layout, target)];
  const stairs = layout.stairs.find(
    (s) =>
      (s.bottom.floor === from.floor && s.top.floor === target.floor) ||
      (s.top.floor === from.floor && s.bottom.floor === target.floor),
  );
  if (!stairs) throw new Error(`No stairs between ${from.floor} and ${target.floor}`);
  const [start, end] =
    stairs.bottom.floor === from.floor ? [stairs.bottom, stairs.top] : [stairs.top, stairs.bottom];
  return [toScreen(layout, start), toScreen(layout, end), toScreen(layout, target)];
}

/** The stairs end the player stands at (within a few pixels), so ↑/↓ can take them. */
export function stairsEndAt(
  layout: Layout,
  point: FloorPoint,
): { here: FloorPoint; other: FloorPoint; goesUp: boolean } | undefined {
  for (const s of layout.stairs) {
    if (s.bottom.floor === point.floor && Math.abs(s.bottom.x - point.x) <= 6) {
      return { here: s.bottom, other: s.top, goesUp: true };
    }
    if (s.top.floor === point.floor && Math.abs(s.top.x - point.x) <= 6) {
      return { here: s.top, other: s.bottom, goesUp: false };
    }
  }
  return undefined;
}
