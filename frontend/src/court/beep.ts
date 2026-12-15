import { BEEP } from '../i18n/gameText';

/** A piece of a judge line: plain text or the swear word that may be bleeped. */
export type LinePart = { text: string } | { beep: true };

/** Splits a resolved line at the bleep markers, so the court can draw the BEEP box. */
export function splitBeep(line: string): LinePart[] {
  const parts: LinePart[] = [];
  line.split(BEEP).forEach((text, i) => {
    if (i > 0) parts.push({ beep: true });
    if (text) parts.push({ text });
  });
  return parts;
}
