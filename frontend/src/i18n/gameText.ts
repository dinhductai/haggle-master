import type { LineRef } from '../api/types';
import { formatClock, formatSpokenMoney } from './format';
import type { Locale } from './i18n';

/**
 * Game text of one language (`content/locales/<locale>.json`): names and descriptions as strings,
 * dialogue as arrays of numbered lines.
 */
export type GameText = Readonly<Record<string, string | readonly string[]>>;

/** Where the dev server and Caddy serve content (docs/plans/M2-ban-choi-duoc.md). */
export const gameTextUrl = (locale: Locale): string => `/content/locales/${locale}.json`;

/** Marks the bleep in judge lines; the court UI draws it as a black "BEEP" box. */
export const BEEP = '\u0007';

const MONEY_PARAMS = new Set(['ask', 'amount', 'budget']);
const CLOCK_PARAMS = new Set(['deadline']);

/** A name or description by key; the key itself when missing, so gaps show up on screen. */
export function gameString(text: GameText, key: string): string {
  const value = text[key];
  return typeof value === 'string' ? value : key;
}

/**
 * The text of a server `LineRef` such as `seller.counter.BRASH.1`: line 1 of
 * `dialogue.seller.counter.BRASH`. Money and clock parameters are formatted, `item` becomes the
 * item's name and also fills `{unit}`, and `{BEEP}` becomes {@link BEEP}.
 */
/** How many variants a dialogue has, such as 2 for `mom.task`; 0 when it is missing. */
export function lineCount(text: GameText, dialogue: string): number {
  const lines = text[`dialogue.${dialogue}`];
  return Array.isArray(lines) ? lines.length : 0;
}

export function resolveLine(text: GameText, ref: LineRef, locale: Locale): string {
  const dot = ref.key.lastIndexOf('.');
  const base = `dialogue.${ref.key.slice(0, dot)}`;
  const index = Number(ref.key.slice(dot + 1));
  const lines = text[base];
  const line = Array.isArray(lines) ? lines[index] : undefined;
  if (line === undefined) {
    return ref.key;
  }
  return line.replace(/\{(\w+)\}/g, (placeholder: string, name: string) => {
    if (name === 'BEEP') {
      return BEEP;
    }
    const itemId = ref.params['item'];
    if (name === 'unit' && itemId !== undefined) {
      return gameString(text, `items.${itemId}.unit`);
    }
    const value = ref.params[name];
    if (value === undefined) {
      return placeholder;
    }
    if (name === 'item') {
      return gameString(text, `items.${value}.name`);
    }
    if (MONEY_PARAMS.has(name) && typeof value === 'number') {
      return formatSpokenMoney(value, locale);
    }
    if (CLOCK_PARAMS.has(name) && typeof value === 'number') {
      return formatClock(value);
    }
    return String(value);
  });
}
