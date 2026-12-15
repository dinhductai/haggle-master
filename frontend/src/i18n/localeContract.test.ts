import { describe, expect, it } from 'vitest';
import gameEn from './fixture/en.json';
import gameVi from './fixture/vi.json';
import uiEn from './en.json';
import uiVi from './vi.json';
import { compareLocales } from './localeContract';

describe('compareLocales', () => {
  it('accepts the interface text', () => {
    expect(compareLocales(uiVi, uiEn)).toEqual([]);
  });

  it('accepts the game text fixture', () => {
    expect(compareLocales(gameVi, gameEn)).toEqual([]);
  });

  it('reports missing keys, line counts, placeholders and empty text', () => {
    const problems = compareLocales(
      { a: 'x', b: ['1', '2'], c: '{ask}', d: ' ' },
      { b: ['1'], c: '{amount}', d: 'y', e: 'z' },
    );

    expect(problems).toEqual([
      'en is missing a',
      'vi is missing e',
      'b has 2 line(s) in vi, 1 in en',
      'c[0] placeholders differ',
      'd[0] is empty',
    ]);
  });
});
