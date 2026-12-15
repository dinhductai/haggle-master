import type { LineRef } from '../api/types';
import en from './en.json';
import { formatMoney } from './format';
import { gameString, gameTextUrl, lineCount, resolveLine, type GameText } from './gameText';
import vi from './vi.json';

/**
 * All text the player reads (docs/06-frontend.md section 10). Interface text ships with the client;
 * game text (items, sellers, dialogue) is fetched from content/locales at boot.
 */
export type Locale = 'vi' | 'en';

export const LOCALES: readonly Locale[] = ['vi', 'en'];

export type MessageKey = keyof typeof vi;

export const messages: Record<Locale, Record<MessageKey, string>> = { vi, en };

const gameTexts: Record<Locale, GameText> = { vi: {}, en: {} };
const listeners = new Set<(locale: Locale) => void>();
let current: Locale = 'vi';

export function isLocale(value: unknown): value is Locale {
  return value === 'vi' || value === 'en';
}

/** Switches language and tells every listener, so open screens redraw at once. */
export function setLocale(locale: Locale): void {
  current = locale;
  if (typeof document !== 'undefined') {
    document.documentElement.lang = locale;
  }
  listeners.forEach((listener) => listener(locale));
}

export function getLocale(): Locale {
  return current;
}

/** Calls `listener` on every language change; returns the function that stops it. */
export function onLocaleChange(listener: (locale: Locale) => void): () => void {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

/** Interface text for `key`, replacing `{name}` placeholders with `params`. */
export function t(key: MessageKey, params: Record<string, string | number> = {}): string {
  return messages[current][key].replace(/\{(\w+)\}/g, (placeholder, name: string) =>
    name in params ? String(params[name]) : placeholder,
  );
}

export function setGameText(locale: Locale, text: GameText): void {
  gameTexts[locale] = text;
}

/** Fetches the game text of both languages, so switching later needs no network. */
export async function loadGameText(fetcher: typeof fetch): Promise<void> {
  await Promise.all(
    LOCALES.map(async (locale) => {
      const response = await fetcher(gameTextUrl(locale));
      if (!response.ok) {
        throw new Error(`Cannot load ${gameTextUrl(locale)}: HTTP ${response.status}`);
      }
      setGameText(locale, (await response.json()) as GameText);
    }),
  );
}

/** A game name or description, such as `items.beef.name`. */
export function g(key: string): string {
  return gameString(gameTexts[current], key);
}

/** The text of a dialogue line the server picked. */
export function line(ref: LineRef): string {
  return resolveLine(gameTexts[current], ref, current);
}

/**
 * A dialogue line the client picks itself (the mom's task): variant `seed` modulo the number of
 * variants, so the same day always shows the same line.
 */
export function pickLine(dialogue: string, seed: number, params: LineRef['params'] = {}): LineRef {
  const count = Math.max(1, lineCount(gameTexts[current], dialogue));
  return { key: `${dialogue}.${((seed % count) + count) % count}`, params };
}

/** A price as shown on labels, in the current language. */
export function money(vnd: number): string {
  return formatMoney(vnd, current);
}
