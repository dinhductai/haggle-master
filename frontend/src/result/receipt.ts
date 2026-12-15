import type { DayResultView, PlayerView, ShopOffer } from '../api/types';

/** One line of mom's check (mockups 07a/07b): what was bought and how it compares with the market. */
export interface ReceiptLine {
  itemId: string;
  pricePaid: number | null;
  marketPrice: number;
  /** SAVED and OVERPAID come with `difference`, the gap to the market price. */
  mark: 'MISSING' | 'OVERPAID' | 'FAIR' | 'SAVED';
  difference: number;
}

export function receiptLines(result: Pick<DayResultView, 'items'>): ReceiptLine[] {
  return result.items.map(({ itemId, purchased, pricePaid, marketPrice }) => {
    if (!purchased || pricePaid === null) {
      return { itemId, pricePaid: null, marketPrice, mark: 'MISSING', difference: 0 };
    }
    const difference = Math.abs(pricePaid - marketPrice);
    const mark = pricePaid > marketPrice ? 'OVERPAID' : pricePaid < marketPrice ? 'SAVED' : 'FAIR';
    return { itemId, pricePaid, marketPrice, mark, difference };
  });
}

/** Why mom is angry, in the order the bottom bar tells it: overpaid by how much, what is missing, late. */
export function punishmentParts(result: Pick<DayResultView, 'reasons' | 'items'>): {
  overpaidBy: number;
  missing: string[];
  late: boolean;
} {
  const lines = receiptLines(result);
  return {
    overpaidBy: result.reasons.includes('OVERPAID')
      ? lines.filter((l) => l.mark === 'OVERPAID').reduce((sum, l) => sum + l.difference, 0)
      : 0,
    missing: lines.filter((l) => l.mark === 'MISSING').map((l) => l.itemId),
    late: result.reasons.includes('LATE'),
  };
}

/** What a shop button shows: owned skills cannot be bought twice; snacks never count as owned. */
export function shopButton(
  offer: ShopOffer,
  player: Pick<PlayerView, 'piggyBalance'>,
): 'OWNED' | 'TOO_POOR' | 'BUY' {
  if (offer.kind === 'SKILL' && offer.owned) return 'OWNED';
  return offer.price > player.piggyBalance ? 'TOO_POOR' : 'BUY';
}
