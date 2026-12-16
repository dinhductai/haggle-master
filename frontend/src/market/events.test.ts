import { describe, expect, it } from 'vitest';
import { eventNotes } from './events';

describe('eventNotes', () => {
  it('shows nothing after an ordinary walk', () => {
    expect(eventNotes([], 200000, 200000)).toEqual([]);
  });

  it('keeps the order the events happened in', () => {
    expect(eventNotes(['GOSSIP', 'PICKPOCKET'], 200000, 180000).map((n) => n.event)).toEqual([
      'GOSSIP',
      'PICKPOCKET',
    ]);
  });

  it('works out what the pickpocket took from the cash before and after the walk', () => {
    expect(eventNotes(['PICKPOCKET'], 15000, 0)).toEqual([
      {
        event: 'PICKPOCKET',
        title: 'event.pickpocketTitle',
        text: 'event.pickpocketText',
        amount: 15000,
      },
    ]);
  });

  it('costs no money when the neighbour stops you', () => {
    expect(eventNotes(['GOSSIP'], 200000, 200000)[0]!.amount).toBe(0);
  });
});
