import { afterEach, describe, expect, it } from 'vitest';
import { messages, setLocale, t } from './i18n';

const placeholders = (text: string): string[] =>
  [...text.matchAll(/\{(\w+)\}/g)].map((match) => match[1] ?? '').sort();

describe('locale files', () => {
  it('have the same keys in vi and en', () => {
    expect(Object.keys(messages.en).sort()).toEqual(Object.keys(messages.vi).sort());
  });

  it('have no empty text', () => {
    for (const locale of ['vi', 'en'] as const) {
      for (const [key, text] of Object.entries(messages[locale])) {
        expect(text.trim(), `${locale}:${key}`).not.toBe('');
      }
    }
  });

  it('use the same placeholders for every key', () => {
    for (const key of Object.keys(messages.vi) as (keyof typeof messages.vi)[]) {
      expect(placeholders(messages.en[key]), key).toEqual(placeholders(messages.vi[key]));
    }
  });
});

describe('t', () => {
  afterEach(() => setLocale('vi'));

  it('returns text in the current locale', () => {
    setLocale('en');
    expect(t('title.subtitle')).toBe('The Market Courtroom');
    setLocale('vi');
    expect(t('title.subtitle')).toBe('Phiên Tòa Đi Chợ');
  });
});
