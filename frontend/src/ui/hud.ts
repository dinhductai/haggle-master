import type { DayView, PlayerView } from '../api/types';
import { money, t } from '../i18n/i18n';
import { formatClock } from '../i18n/format';
import { el } from './dom';

/** Wooden top bar (mockups 02 and 03): day, clock, cash in pocket, piggy bank. */
export function hud(day: DayView, player: PlayerView | null): HTMLElement {
  return el('div', { className: 'wood hud' }, [
    el('div', { className: 'plate title hud-day', text: t('hud.day', { number: day.number }) }),
    el('div', { className: 'plate', text: formatClock(day.clock) }),
    el('div', { className: 'plate', text: money(day.cashLeft) }),
    el('span', { className: 'hud-gap' }),
    ...(player
      ? [
          el('div', {
            className: 'plate',
            text: t('hud.piggy', { amount: money(player.piggyBalance) }),
          }),
        ]
      : []),
  ]);
}
