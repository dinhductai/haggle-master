import en from './en.json';
import vi from './vi.json';

/**
 * UI text lookup. Game text (items, sellers, dialogue) comes from content/locales in M1-M2;
 * money and clock formatting are added with the HUD in M2.
 */
export type Locale = 'vi' | 'en';

export type MessageKey = keyof typeof vi;

export const messages: Record<Locale, Record<MessageKey, string>> = { vi, en };

let current: Locale = 'vi';

export function setLocale(locale: Locale): void {
  current = locale;
  if (typeof document !== 'undefined') {
    document.documentElement.lang = locale;
    document.title = messages[locale]['title.name'];
  }
}

export function getLocale(): Locale {
  return current;
}

/** Returns the text for `key`, replacing `{name}` placeholders with `params`. */
export function t(key: MessageKey, params: Record<string, string | number> = {}): string {
  return messages[current][key].replace(/\{(\w+)\}/g, (placeholder, name: string) =>
    name in params ? String(params[name]) : placeholder,
  );
}
