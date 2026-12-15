/** Offers are whole thousands of VND (docs/03-domain-rules.md). */
export const STEP = 1000;
export const BIG_STEP = 5000;

const floorThousands = (vnd: number): number => Math.floor(vnd / STEP) * STEP;

/** The first offer shown: half the asking price, in thousands, at least 1,000. */
export function openingOffer(ask: number): number {
  return Math.max(STEP, floorThousands(ask / 2));
}

/** ◄ / ► change the offer by 1,000, or 5,000 with Shift; it stays between 1,000 and the ask. */
export function stepOffer(amount: number, direction: 1 | -1, big: boolean, ask: number): number {
  const next = amount + direction * (big ? BIG_STEP : STEP);
  return Math.min(Math.max(STEP, floorThousands(ask)), Math.max(STEP, next));
}

/**
 * A typed offer: digits only; small numbers mean thousands ("50" is 50,000), anything else is
 * rounded down to whole thousands. Null when nothing usable was typed.
 */
export function parseOffer(text: string): number | null {
  const digits = text.replace(/\D/g, '');
  if (!digits) return null;
  const value = Number(digits);
  const vnd = value < STEP ? value * STEP : floorThousands(value);
  return vnd >= STEP ? vnd : null;
}
