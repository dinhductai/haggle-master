import { readFileSync } from 'node:fs';
import path from 'node:path';
import { describe, expect, it } from 'vitest';
import { compareLocales } from '../src/i18n/localeContract';

const contentDir = process.env.GAME_CONTENT_DIR;

/** Real game text lives outside git; CI has none, so this runs only where the folder is set. */
describe.skipIf(!contentDir)('real content locales', () => {
  it('match between Vietnamese and English', () => {
    const read = (locale: string) =>
      JSON.parse(
        readFileSync(path.join(contentDir ?? '', 'locales', `${locale}.json`), 'utf8'),
      ) as Record<string, string | string[]>;

    expect(compareLocales(read('vi'), read('en'))).toEqual([]);
  });
});
