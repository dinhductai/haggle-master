import { describe, expect, it } from 'vitest';
import en from './fixture/en.json';
import vi from './fixture/vi.json';
import { BEEP, gameString, lineCount, resolveLine } from './gameText';

describe('resolveLine', () => {
  it('picks the numbered line and formats item, unit and spoken money', () => {
    const ref = { key: 'seller.callout.BRASH.0', params: { item: 'beef', ask: 140000 } };

    expect(resolveLine(vi, ref, 'vi')).toBe('Thịt bò ngon đây! 140 nghìn một ký!');
    expect(resolveLine(en, ref, 'en')).toBe('Lovely Beef! 140k a kg!');
  });

  it('formats budget as money and deadline as a clock', () => {
    const ref = { key: 'mom.task.0', params: { budget: 200000, deadline: 1110 } };

    expect(resolveLine(vi, ref, 'vi')).toBe('Cầm 200 nghìn ra chợ, 18:30 mẹ nấu cơm.');
  });

  it('marks the bleep for the court UI', () => {
    const line = resolveLine(vi, { key: 'judge.absurd.0', params: {} }, 'vi');

    expect(line).toBe(`Mày xàm ${BEEP} quá m ơi!`);
  });

  it('shows the key when a line is missing', () => {
    expect(resolveLine(vi, { key: 'seller.callout.BRASH.7', params: {} }, 'vi')).toBe(
      'seller.callout.BRASH.7',
    );
  });
});

describe('gameString', () => {
  it('returns names and falls back to the key', () => {
    expect(gameString(en, 'items.beef.name')).toBe('Beef');
    expect(gameString(en, 'items.carp.name')).toBe('items.carp.name');
  });
});

describe('lineCount', () => {
  it('counts the variants of a dialogue', () => {
    expect(lineCount(vi, 'seller.callout.BRASH')).toBe(2);
    expect(lineCount(vi, 'mom.task')).toBe(1);
    expect(lineCount(vi, 'mom.nothing')).toBe(0);
  });
});
