import en from './en.json';
import type { Locale } from './i18n';
import vi from './vi.json';

/** Money patterns and digit grouping per language come from the interface text files. */
const patterns = { vi, en } as const;

const groupDigits = (value: number, separator: string): string =>
  Math.trunc(value)
    .toString()
    .replace(/\B(?=(\d{3})+(?!\d))/g, separator);

/** Prices on labels and in the HUD, as `money.label` says (for example 140,000 with a symbol). */
export function formatMoney(vnd: number, locale: Locale): string {
  const text = patterns[locale];
  const amount = groupDigits(Math.abs(vnd), text['money.groupSeparator']);
  return (vnd < 0 ? '-' : '') + text['money.label'].replace('{amount}', amount);
}

/** Prices as sellers say them, in thousands (`money.spoken`). Amounts are multiples of 1,000. */
export function formatSpokenMoney(vnd: number, locale: Locale): string {
  const text = patterns[locale];
  const thousands = groupDigits(vnd / 1000, text['money.groupSeparator']);
  return text['money.spoken'].replace('{thousands}', thousands);
}

/** Minutes since 00:00 as `HH:MM`, the same in both languages. */
export function formatClock(minutes: number): string {
  const hours = Math.floor(minutes / 60);
  const rest = minutes % 60;
  return `${String(hours).padStart(2, '0')}:${String(rest).padStart(2, '0')}`;
}
