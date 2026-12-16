import { describe, expect, it } from 'vitest';
import type { CourtActionResult, Outcome } from '../api/types';
import { BEEP } from '../i18n/gameText';
import { splitBeep } from './beep';
import { effectsFor } from './effects';
import { openingOffer, parseOffer, stepOffer } from './offer';

function result(
  outcome: Outcome,
  reaction: Partial<CourtActionResult['reaction']> = {},
  status: CourtActionResult['session']['status'] = 'OPEN',
): CourtActionResult {
  return {
    outcome,
    reaction: {
      sellerLine: { key: 'seller.counter.BRASH.0', params: {} },
      judgeLine: null,
      catsLaugh: false,
      heartLost: false,
      ...reaction,
    },
    purchase: null,
    session: {
      sessionId: 's',
      dayId: 'd',
      stallId: 'ba-tu-beef',
      sellerId: 'ba-tu',
      itemId: 'beef',
      status,
      dignity: 2,
      currentAsk: 135000,
      complaints: [],
      clock: 1000,
      deadline: 1110,
      cashLeft: 200000,
      lastSellerLine: null,
      events: [],
    },
  };
}

const ridicule = {
  judgeLine: { key: 'judge.absurd.0', params: {} },
  catsLaugh: true,
  heartLost: true,
};

describe('effectsFor', () => {
  it('laughs at absurd offers and wrong complaints', () => {
    for (const outcome of ['OFFER_ABSURD', 'COMPLAINT_INVALID'] as const) {
      expect(effectsFor(result(outcome, ridicule))).toEqual({
        meme: true,
        catsLaugh: true,
        judgeSlam: true,
        heartLost: true,
        objection: false,
        sold: false,
        banned: false,
        sellerPose: 'laugh',
      });
    }
  });

  it('shouts objection on a valid complaint', () => {
    const effects = effectsFor(result('COMPLAINT_VALID'));
    expect(effects.objection).toBe(true);
    expect(effects.meme).toBe(false);
    expect(effects.sellerPose).toBe('crossed');
  });

  it('only lets the seller speak on a counter or a final price', () => {
    for (const outcome of ['OFFER_COUNTERED', 'OFFER_FINAL'] as const) {
      const effects = effectsFor(result(outcome));
      expect(effects).toMatchObject({ meme: false, objection: false, sold: false });
      expect(effects.sellerPose).toBe('idle');
    }
  });

  it('stamps a sale for an accepted offer or the ask', () => {
    expect(effectsFor(result('OFFER_ACCEPTED')).sold).toBe(true);
    expect(effectsFor(result('ACCEPTED_ASK')).sold).toBe(true);
  });

  it('closes the session when the seller bans you', () => {
    const effects = effectsFor(result('OFFER_ABSURD', ridicule, 'BANNED'));
    expect(effects.banned).toBe(true);
    expect(effects.sellerPose).toBe('point');
  });
});

describe('offers', () => {
  it('opens at half the ask in thousands', () => {
    expect(openingOffer(135000)).toBe(67000);
    expect(openingOffer(1000)).toBe(1000);
  });

  it('steps by 1,000 or 5,000 between 1,000 and the ask', () => {
    expect(stepOffer(50000, 1, false, 135000)).toBe(51000);
    expect(stepOffer(50000, -1, true, 135000)).toBe(45000);
    expect(stepOffer(2000, -1, true, 135000)).toBe(1000);
    expect(stepOffer(133000, 1, true, 135000)).toBe(135000);
  });

  it('reads typed amounts', () => {
    expect(parseOffer('50')).toBe(50000);
    expect(parseOffer('50.000đ')).toBe(50000);
    expect(parseOffer('118500')).toBe(118000);
    expect(parseOffer('abc')).toBeNull();
    expect(parseOffer('0')).toBeNull();
  });
});

describe('splitBeep', () => {
  it('cuts a line at each bleep', () => {
    expect(splitBeep(`You're full of ${BEEP}, kid!`)).toEqual([
      { text: "You're full of " },
      { beep: true },
      { text: ', kid!' },
    ]);
    expect(splitBeep('No swearing')).toEqual([{ text: 'No swearing' }]);
  });
});
