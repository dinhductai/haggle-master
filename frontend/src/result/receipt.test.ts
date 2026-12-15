import { describe, expect, it } from 'vitest';
import type { ShopOffer } from '../api/types';
import { punishmentParts, receiptLines, shopButton } from './receipt';

const items = [
  { itemId: 'beef', purchased: true, pricePaid: 140000, marketPrice: 125000 },
  { itemId: 'carp', purchased: false, pricePaid: null, marketPrice: 55000 },
  { itemId: 'water-spinach', purchased: true, pricePaid: 10000, marketPrice: 10000 },
  { itemId: 'tomato', purchased: true, pricePaid: 24000, marketPrice: 26000 },
];

describe('receiptLines', () => {
  it('marks each item against the market price', () => {
    expect(receiptLines({ items }).map((l) => [l.itemId, l.mark, l.difference])).toEqual([
      ['beef', 'OVERPAID', 15000],
      ['carp', 'MISSING', 0],
      ['water-spinach', 'FAIR', 0],
      ['tomato', 'SAVED', 2000],
    ]);
  });
});

describe('punishmentParts', () => {
  it('sums what was overpaid and lists what is missing', () => {
    expect(punishmentParts({ items, reasons: ['OVERPAID', 'MISSING_ITEM'] })).toEqual({
      overpaidBy: 15000,
      missing: ['carp'],
      late: false,
    });
  });

  it('only blames prices when mom does', () => {
    expect(punishmentParts({ items: items.slice(0, 1), reasons: ['LATE'] })).toEqual({
      overpaidBy: 0,
      missing: [],
      late: true,
    });
  });
});

describe('shopButton', () => {
  const skill: ShopOffer = { itemId: 'SWEET_TALK', kind: 'SKILL', price: 30000, owned: false };
  const snack: ShopOffer = { itemId: 'CHIPS', kind: 'SNACK', price: 5000, owned: false };

  it('sells what the piggy bank can pay for', () => {
    expect(shopButton(skill, { piggyBalance: 30000 })).toBe('BUY');
    expect(shopButton(skill, { piggyBalance: 29000 })).toBe('TOO_POOR');
  });

  it('does not sell an owned skill again, but snacks any time', () => {
    expect(shopButton({ ...skill, owned: true }, { piggyBalance: 99000 })).toBe('OWNED');
    expect(shopButton({ ...snack, owned: true }, { piggyBalance: 99000 })).toBe('BUY');
  });
});
