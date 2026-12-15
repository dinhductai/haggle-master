import { isLocale, type Locale } from '../i18n/i18n';

/** Player preferences, kept in the browser only (docs/01-game-design.md section 12). */
export interface Settings {
  /** 0 to 100. */
  volume: number;
  muted: boolean;
  /** Cheeky mode: show the judge's swear words instead of a bleep. */
  uncensored: boolean;
}

export const LOCALE_KEY = 'hm.locale';
export const SETTINGS_KEY = 'hm.settings';

export const DEFAULT_SETTINGS: Settings = { volume: 70, muted: false, uncensored: false };

type Store = Pick<Storage, 'getItem' | 'setItem'>;

/** The saved language, or null on the first visit (then the language screen shows). */
export function savedLocale(storage: Store): Locale | null {
  const value = storage.getItem(LOCALE_KEY);
  return isLocale(value) ? value : null;
}

export function saveLocale(storage: Store, locale: Locale): void {
  storage.setItem(LOCALE_KEY, locale);
}

/** Preselected on the language screen: Vietnamese for vi*, English otherwise. */
export function browserLocale(languages: readonly string[]): Locale {
  return languages[0]?.toLowerCase().startsWith('vi') ? 'vi' : 'en';
}

/** Saved settings; anything missing or broken falls back to the defaults. */
export function loadSettings(storage: Store): Settings {
  let saved: unknown;
  try {
    saved = JSON.parse(storage.getItem(SETTINGS_KEY) ?? '{}');
  } catch {
    return { ...DEFAULT_SETTINGS };
  }
  const value = (typeof saved === 'object' && saved !== null ? saved : {}) as Partial<
    Record<keyof Settings, unknown>
  >;
  return {
    volume:
      typeof value.volume === 'number' && Number.isFinite(value.volume)
        ? Math.min(100, Math.max(0, Math.round(value.volume)))
        : DEFAULT_SETTINGS.volume,
    muted: typeof value.muted === 'boolean' ? value.muted : DEFAULT_SETTINGS.muted,
    uncensored:
      typeof value.uncensored === 'boolean' ? value.uncensored : DEFAULT_SETTINGS.uncensored,
  };
}

export function saveSettings(storage: Store, settings: Settings): void {
  storage.setItem(SETTINGS_KEY, JSON.stringify(settings));
}
