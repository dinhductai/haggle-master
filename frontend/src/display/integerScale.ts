/**
 * Largest whole-number zoom at which a base resolution fits inside the available area.
 *
 * Pixel art stays crisp only at integer scales, so fractional fits are rounded down. The result is
 * never below 1: a window smaller than the base resolution still shows the game at 1x (cropped by
 * the browser) instead of a broken 0x canvas.
 */
export function integerScale(
  availableWidth: number,
  availableHeight: number,
  baseWidth: number,
  baseHeight: number,
): number {
  if (baseWidth <= 0 || baseHeight <= 0) {
    throw new RangeError('Base resolution must be positive');
  }
  const fit = Math.min(availableWidth / baseWidth, availableHeight / baseHeight);
  return Number.isFinite(fit) ? Math.max(1, Math.floor(fit)) : 1;
}
