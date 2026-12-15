import { describe, expect, it } from 'vitest';
import { formatClock, formatMoney, formatSpokenMoney } from './format';

describe('formatMoney', () => {
  it('writes Vietnamese prices with dots and đ', () => {
    expect(formatMoney(140_000, 'vi')).toBe('140.000đ');
    expect(formatMoney(1_250_000, 'vi')).toBe('1.250.000đ');
    expect(formatMoney(0, 'vi')).toBe('0đ');
  });

  it('writes English prices with commas and ₫ in front', () => {
    expect(formatMoney(140_000, 'en')).toBe('₫140,000');
    expect(formatMoney(-5_000, 'en')).toBe('-₫5,000');
  });
});

describe('formatSpokenMoney', () => {
  it('says thousands the way sellers do', () => {
    expect(formatSpokenMoney(140_000, 'vi')).toBe('140 nghìn');
    expect(formatSpokenMoney(140_000, 'en')).toBe('140k');
    expect(formatSpokenMoney(1_200_000, 'vi')).toBe('1.200 nghìn');
  });
});

describe('formatClock', () => {
  it('pads hours and minutes', () => {
    expect(formatClock(16 * 60 + 45)).toBe('16:45');
    expect(formatClock(6 * 60 + 5)).toBe('06:05');
    expect(formatClock(0)).toBe('00:00');
  });
});
