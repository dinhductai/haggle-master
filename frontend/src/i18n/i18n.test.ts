import { afterEach, describe, expect, it, vi as mock } from 'vitest';
import gameEn from './fixture/en.json';
import gameVi from './fixture/vi.json';
import {
  g,
  line,
  loadGameText,
  money,
  onLocaleChange,
  pickLine,
  setGameText,
  setLocale,
  t,
} from './i18n';

describe('i18n', () => {
  afterEach(() => setLocale('vi'));

  it('returns interface text in the current locale', () => {
    setLocale('en');
    expect(t('title.subtitle')).toBe('The Market Courtroom');
    setLocale('vi');
    expect(t('title.subtitle')).toBe('Bậc Thầy Trả Giá');
  });

  it('switches game text, lines and money together', () => {
    setGameText('vi', gameVi);
    setGameText('en', gameEn);
    const callout = { key: 'seller.callout.BRASH.1', params: { item: 'beef' } };

    setLocale('en');
    expect([g('items.beef.name'), line(callout), money(140000)]).toEqual([
      'Beef',
      'Fresh Beef!',
      '₫140,000',
    ]);
    setLocale('vi');
    expect([g('items.beef.name'), line(callout), money(140000)]).toEqual([
      'Thịt bò',
      'Thịt bò tươi rói!',
      '140.000đ',
    ]);
  });

  it('tells listeners about a change until they stop listening', () => {
    const listener = mock.fn();
    const stop = onLocaleChange(listener);

    setLocale('en');
    stop();
    setLocale('vi');

    expect(listener).toHaveBeenCalledTimes(1);
    expect(listener).toHaveBeenCalledWith('en');
  });

  it('loads both languages of game text', async () => {
    const fetcher = mock.fn(
      async (url: string | URL | Request) =>
        new Response(JSON.stringify(String(url).includes('/en.') ? gameEn : gameVi)),
    );

    await loadGameText(fetcher as typeof fetch);

    expect(fetcher).toHaveBeenCalledWith('/content/locales/vi.json');
    expect(fetcher).toHaveBeenCalledWith('/content/locales/en.json');
  });

  it('fails loudly when game text is missing', async () => {
    const fetcher = async () => new Response('', { status: 404 });

    await expect(loadGameText(fetcher as typeof fetch)).rejects.toThrow('HTTP 404');
  });
  it('picks the same variant for the same seed', () => {
    setGameText('vi', gameVi);

    expect(pickLine('seller.callout.BRASH', 3, { item: 'beef' })).toEqual({
      key: 'seller.callout.BRASH.1',
      params: { item: 'beef' },
    });
    expect(pickLine('seller.callout.BRASH', 4).key).toBe('seller.callout.BRASH.0');
    expect(pickLine('mom.nothing', 7).key).toBe('mom.nothing.0');
  });
});
