import type { SheetInfo } from './art';

/** Frames a pose loops through, each held for its own number of milliseconds. */
type Loop = readonly (readonly [frame: string, ms: number])[];

/**
 * Poses that move while they last (F4-04). The second frames come from the art generator; a sheet
 * drawn before them only has the first frame, so the pose simply stands still there.
 */
export const LOOPS: Readonly<Record<string, Loop>> = {
  idle: [
    ['idle', 1100],
    ['breathe', 700],
  ],
  walk: [
    ['walk0', 125],
    ['walk1', 125],
    ['walk2', 125],
    ['walk3', 125],
  ],
  call: [
    ['call0', 320],
    ['call1', 320],
  ],
  point: [
    ['point', 140],
    ['point-shake', 140],
  ],
  laugh: [
    ['laugh', 180],
    ['laugh-shake', 180],
  ],
  cry: [
    ['cry', 260],
    ['cry-sob', 260],
  ],
  ride: [
    ['ride0', 110],
    ['ride1', 110],
  ],
};

/**
 * The frame to show for a pose at a moment of the scene clock. `offset` shifts the loop so people
 * standing side by side do not breathe in step. A pose without a loop is its own frame; a pose the
 * sheet cannot draw at all falls back to `idle`.
 */
export function animFrame(
  sheet: Pick<SheetInfo, 'frames'>,
  pose: string,
  time: number,
  offset = 0,
): string {
  const loop = (LOOPS[pose] ?? [[pose, 1]]).filter(([frame]) => sheet.frames.includes(frame));
  if (loop.length === 0) return 'idle';
  const total = loop.reduce((sum, [, ms]) => sum + ms, 0);
  let at = (((time + offset) % total) + total) % total;
  for (const [frame, ms] of loop) {
    if (at < ms) return frame;
    at -= ms;
  }
  return loop[0]![0];
}
