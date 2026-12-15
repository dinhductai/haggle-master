import type { Locale } from './i18n';

const groupDigits = (vnd: number, separator: string): string =>
  Math.trunc(vnd)
    .toString()
    .replace(/\B(?=(\d{3})+(?!\d))/g, separator);

/** Prices on labels and in the HUD: vi `140.000đ`, en `₫140,000`. */
export function formatMoney(vnd: number, locale: Locale): string {
  const sign = vnd < 0 ? '-' : '';
  const digits = groupDigits(Math.abs(vnd), locale === 'vi' ? '.' : ',');
  return locale === 'vi' ? `${sign}${digits}đ` : `${sign}₫${digits}`;
}

/** Prices as sellers say them: vi `140 nghìn`, en `140k`. Amounts are multiples of 1,000. */
export function formatSpokenMoney(vnd: number, locale: Locale): string {
  const thousands = groupDigits(vnd / 1000, locale === 'vi' ? '.' : ',');
  return locale === 'vi' ? `${thousands} nghìn` : `${thousands}k`;
}

/** Minutes since 00:00 as `HH:MM`, the same in both languages. */
export function formatClock(minutes: number): string {
  const hours = Math.floor(minutes / 60);
  const rest = minutes % 60;
  return `${String(hours).padStart(2, '0')}:${String(rest).padStart(2, '0')}`;
}
