import Phaser from 'phaser';
import { formatClock } from '../i18n/format';
import { g, line, money, pickLine, t } from '../i18n/i18n';
import { state } from '../state/store';
import { el } from '../ui/dom';
import { hud } from '../ui/hud';
import { showScreen } from '../ui/screen';
import { goTo } from '../ui/transition';

/** Mom hands over the money and the list (mockup 02); the day was started by the title screen. */
export class HomeScene extends Phaser.Scene {
  constructor() {
    super('HomeScene');
  }

  create(): void {
    if (!state.day) throw new Error('HomeScene needs the day from POST /api/days');
    this.add.image(0, 0, 'house-task').setOrigin(0);
    showScreen(this, () => this.render());
  }

  private render(): HTMLElement[] {
    const day = state.day;
    if (!day) return [];
    const momLine = pickLine('mom.task', day.number - 1, {
      budget: day.budget,
      deadline: day.deadline,
    });
    return [
      hud(day, state.player),
      el('div', { className: 'paper mom-list' }, [
        el('span', { className: 'title mom-list-title', text: t('home.listTitle') }),
        el(
          'ul',
          {},
          day.shoppingList.map(({ itemId }) =>
            el('li', {
              text: t('home.listItem', {
                name: g(`items.${itemId}.name`),
                quantity: g(`items.${itemId}.quantity`),
              }),
            }),
          ),
        ),
        el('span', {
          className: 'mom-list-time',
          text: t('home.cookAt', { time: formatClock(day.deadline) }),
        }),
      ]),
      el('div', { className: 'money-tag', text: money(day.budget) }),
      el('div', { className: 'paper dialogue' }, [
        el('div', { className: 'plate title dialogue-name', text: t('home.mom') }),
        el('p', { text: line(momLine) }),
        el('div', { className: 'dialogue-choices' }, [
          el('button', {
            className: 'plate',
            text: t('home.go'),
            attrs: { autofocus: '' },
            onClick: () => goTo(this, 'MarketScene'),
          }),
        ]),
      ]),
    ];
  }
}
