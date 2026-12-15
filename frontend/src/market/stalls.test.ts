import { describe, expect, it } from 'vitest';
import type { DayView } from '../api/types';
import { deadlinePassed, enterChoices, tickerParts } from './stalls';

const day: DayView = {
  dayId: 'd1',
  number: 1,
  status: 'SHOPPING',
  timeslot: 'AFTERNOON',
  weather: 'HUMID',
  clock: 1010,
  deadline: 1110,
  budget: 200000,
  cashLeft: 200000,
  position: 'entrance',
  shoppingList: [
    { itemId: 'beef', purchase: null },
    { itemId: 'tomato', purchase: null },
    { itemId: 'water-spinach', purchase: { stallId: 'co-ba-veg', pricePaid: 8000 } },
  ],
  stalls: [
    {
      stallId: 'co-ba-veg',
      sellerId: 'co-ba',
      location: 'INDOOR',
      flags: [],
      banned: false,
      items: [
        { itemId: 'water-spinach', askPrice: 10000, sessionStatus: 'BOUGHT' },
        { itemId: 'tomato', askPrice: 20000, sessionStatus: null },
      ],
      callout: { key: 'seller.callout.SWEET.0', params: {} },
    },
    {
      stallId: 'ba-tu-beef',
      sellerId: 'ba-tu',
      location: 'STREET_SIDE',
      flags: ['FLIES'],
      banned: false,
      items: [{ itemId: 'beef', askPrice: 140000, sessionStatus: 'PAUSED' }],
      callout: { key: 'seller.callout.BRASH.0', params: {} },
    },
  ],
};

describe('market stalls', () => {
  it('offers only listed items not bought yet', () => {
    expect(enterChoices(day, 'co-ba-veg')).toEqual(['tomato']);
    expect(enterChoices(day, 'ba-tu-beef')).toEqual(['beef']);
    expect(enterChoices(day, 'nowhere')).toEqual([]);
  });

  it('describes the day in the ticker', () => {
    expect(tickerParts(day, (stall) => stall.stallId)).toEqual([
      { key: 'ticker.AFTERNOON', params: {} },
      { key: 'ticker.HUMID', params: {} },
      { key: 'ticker.streetSide', params: { stall: 'ba-tu-beef' } },
      { key: 'ticker.timeLeft', params: { minutes: 100 } },
    ]);
  });

  it('is late only after the deadline', () => {
    expect(deadlinePassed({ clock: 1109, deadline: 1110 })).toBe(false);
    expect(deadlinePassed({ clock: 1110, deadline: 1110 })).toBe(true);
  });
});
