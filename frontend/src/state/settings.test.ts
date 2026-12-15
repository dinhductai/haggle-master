import { describe, expect, it } from 'vitest';
import {
  browserLocale,
  DEFAULT_SETTINGS,
  loadSettings,
  saveLocale,
  savedLocale,
  saveSettings,
} from './settings';

function memoryStorage(initial: Record<string, string> = {}) {
  const data = new Map(Object.entries(initial));
  return {
    getItem: (key: string) => data.get(key) ?? null,
    setItem: (key: string, value: string) => void data.set(key, value),
  };
}

describe('settings', () => {
  it('has no language until the player picks one', () => {
    const storage = memoryStorage();
    expect(savedLocale(storage)).toBeNull();

    saveLocale(storage, 'en');

    expect(savedLocale(storage)).toBe('en');
  });

  it('ignores a language it does not know', () => {
    expect(savedLocale(memoryStorage({ 'hm.locale': 'fr' }))).toBeNull();
  });

  it('preselects Vietnamese only for Vietnamese browsers', () => {
    expect(browserLocale(['vi-VN', 'en'])).toBe('vi');
    expect(browserLocale(['VI'])).toBe('vi');
    expect(browserLocale(['en-US', 'vi'])).toBe('en');
    expect(browserLocale([])).toBe('en');
  });

  it('reads back what it saved', () => {
    const storage = memoryStorage();
    saveSettings(storage, { volume: 30, muted: true, uncensored: true });

    expect(loadSettings(storage)).toEqual({ volume: 30, muted: true, uncensored: true });
  });

  it('falls back to defaults for missing, broken or out of range values', () => {
    expect(loadSettings(memoryStorage())).toEqual(DEFAULT_SETTINGS);
    expect(loadSettings(memoryStorage({ 'hm.settings': '{not json' }))).toEqual(DEFAULT_SETTINGS);
    expect(loadSettings(memoryStorage({ 'hm.settings': 'null' }))).toEqual(DEFAULT_SETTINGS);
    expect(loadSettings(memoryStorage({ 'hm.settings': '{"volume":250,"muted":"yes"}' }))).toEqual({
      ...DEFAULT_SETTINGS,
      volume: 100,
    });
  });
});
