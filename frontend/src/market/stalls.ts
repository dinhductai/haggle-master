import type { DayView } from '../api/types';

type Stall = DayView['stalls'][number];

/** Items on mom's list, not yet bought, that this stall sells: what entering it can be about. */
export function enterChoices(day: DayView, stallId: string): string[] {
  const stall = day.stalls.find((s) => s.stallId === stallId);
  if (!stall) return [];
  const wanted = new Set(
    day.shoppingList.filter((entry) => entry.purchase === null).map((entry) => entry.itemId),
  );
  return stall.items
    .filter((item) => wanted.has(item.itemId) && item.sessionStatus !== 'BOUGHT')
    .map((item) => item.itemId);
}

/** A piece of the ticker: an interface text key and its parameters. */
export interface TickerPart {
  key: string;
  params: Record<string, string | number>;
}

/** What the ticker says about the day: time of day, weather, roadside dust, time left. */
export function tickerParts(day: DayView, stallSign: (stall: Stall) => string): TickerPart[] {
  const parts: TickerPart[] = [
    { key: `ticker.${day.timeslot}`, params: {} },
    { key: `ticker.${day.weather}`, params: {} },
  ];
  for (const stall of day.stalls) {
    if (stall.location === 'STREET_SIDE') {
      parts.push({ key: 'ticker.streetSide', params: { stall: stallSign(stall) } });
    }
  }
  parts.push({
    key: 'ticker.timeLeft',
    params: { minutes: Math.max(0, day.deadline - day.clock) },
  });
  return parts;
}

/** The server refuses every market action once the clock reaches the deadline (03-domain-rules). */
export function deadlinePassed(day: Pick<DayView, 'clock' | 'deadline'>): boolean {
  return day.clock >= day.deadline;
}
