/** Glyph width of VT323, the interface font, in em, with a margin. */
const VT323_EM_PER_CHAR = 0.43; // measured 0.39 on average; mixed-case lines run wider

/**
 * Font size that fits one line of `text` into `width` board pixels, never above `max`. Used for
 * complaints, whose English texts are much longer than the Vietnamese ones.
 */
export function fitFontSize(text: string, width: number, max: number): number {
  const fit = Math.floor(width / (text.length * VT323_EM_PER_CHAR));
  return Math.min(max, fit);
}
