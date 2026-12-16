import type { DayView, PlayerView } from '../api/types';
import { formatClock } from '../i18n/format';
import { g, money, t, type MessageKey } from '../i18n/i18n';
import type { TickerPart } from '../market/stalls';
import { el } from './dom';

/** Top of the market screen (mockup 03): day, clock, cash on the left, mom's list on the right. */
export function marketHud(day: DayView): HTMLElement[] {
  return [
    el('div', { className: 'wood hud-left' }, [
      el('div', { className: 'plate title hud-day', text: t('hud.day', { number: day.number }) }),
      el('div', { className: 'plate', text: formatClock(day.clock) }),
      el('div', { className: 'plate', text: money(day.cashLeft) }),
    ]),
    el(
      'div',
      { className: 'wood hud-right' },
      day.shoppingList.map(({ itemId, purchase }) =>
        el('div', {
          className: purchase ? 'plate bought' : 'plate',
          text: g(`items.${itemId}.name`),
        }),
      ),
    ),
  ];
}

export interface BottomBarActions {
  onList: () => void;
  onGoHome: () => void;
  onSettings: () => void;
  busy: boolean;
}

/** Bottom bar: List, Piggy bank, the ticker, Settings and Go home. */
export function bottomBar(
  parts: TickerPart[],
  player: PlayerView | null,
  actions: BottomBarActions,
): HTMLElement {
  const ticker = parts.map((part) => t(part.key as MessageKey, part.params)).join(' · ');
  return el('div', { className: 'wood bottom-bar' }, [
    el('button', { className: 'plate', text: t('market.list'), onClick: actions.onList }),
    el('button', {
      className: 'plate',
      text: player ? `${t('market.piggy')} ${money(player.piggyBalance)}` : t('market.piggy'),
      attrs: { disabled: '', title: t('title.soon') },
    }),
    el('div', { className: 'paper ticker' }, [
      el('span', { className: 'ticker-text', text: ticker }),
    ]),
    settingsButton(actions.onSettings),
    el('button', {
      className: 'plate',
      text: t('market.goHome'),
      attrs: actions.busy ? { disabled: '' } : {},
      onClick: actions.onGoHome,
    }),
  ]);
}

/** Gear button that opens Settings from any screen, so the language can change mid-day. */
export function settingsButton(onOpen: () => void): HTMLElement {
  return el('button', {
    className: 'plate settings-gear',
    text: '⚙',
    attrs: { 'aria-label': t('title.settings'), title: t('title.settings') },
    onClick: onOpen,
  });
}
