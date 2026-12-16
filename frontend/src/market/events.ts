import type { MarketEvent } from '../api/types';
import type { MessageKey } from '../i18n/i18n';

/** One dialog box for a random event: its title and text, with the money it cost. */
export interface EventNote {
  event: MarketEvent;
  title: MessageKey;
  text: MessageKey;
  amount: number;
}

/**
 * The dialogs to show after a walk, in the order the events happened. The server does not say how
 * much the pickpocket took on the way to a stall, so it is the cash the walk made disappear.
 */
export function eventNotes(
  events: MarketEvent[],
  cashBefore: number,
  cashAfter: number,
): EventNote[] {
  return events.map((event) =>
    event === 'GOSSIP'
      ? { event, title: 'event.gossipTitle', text: 'event.gossipText', amount: 0 }
      : {
          event,
          title: 'event.pickpocketTitle',
          text: 'event.pickpocketText',
          amount: Math.max(0, cashBefore - cashAfter),
        },
  );
}
