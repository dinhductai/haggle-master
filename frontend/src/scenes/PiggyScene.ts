import Phaser from 'phaser';
import type { PlayerView, ShopOffer } from '../api/types';
import { app } from '../app';
import { g, money, t } from '../i18n/i18n';
import { shopButton } from '../result/receipt';
import { state } from '../state/store';
import { el } from '../ui/dom';
import { errorText } from '../ui/errors';
import { showScreen } from '../ui/screen';
import { goTo } from '../ui/transition';

const PIGGY = '/assets/art/game/piggy.png';

/** The secret piggy bank (mockup 08): balance, stats, and spending on skills and snacks. */
export class PiggyScene extends Phaser.Scene {
  private from = 'TitleScene';
  private offers: ShopOffer[] | null = null;
  private busy = false;
  private toast: string | null = null;
  private redraw: () => void = () => undefined;

  constructor() {
    super('PiggyScene');
  }

  init(data: { from?: string }): void {
    this.from = data.from ?? 'TitleScene';
  }

  create(): void {
    this.offers = null;
    this.busy = false;
    this.toast = null;
    this.add.image(0, 0, 'house-empty').setOrigin(0);
    this.add.rectangle(0, 0, 320, 180, 0x1e120e, 0.6).setOrigin(0);
    this.redraw = showScreen(this, () => this.render());
    void this.fetchShop();
  }

  private async fetchShop(): Promise<void> {
    try {
      const [player, offers] = await Promise.all([app.api.me(), app.api.shopItems()]);
      state.player = player;
      this.offers = offers;
    } catch (error) {
      this.toast = errorText(error);
    }
    this.redraw();
  }

  private async buy(offer: ShopOffer): Promise<void> {
    if (this.busy) return;
    this.busy = true;
    this.toast = null;
    this.redraw();
    try {
      const player: PlayerView = await app.api.buy(offer.itemId);
      state.player = player;
      this.offers = await app.api.shopItems();
      app.sfx.coin();
      const item = g(`shop.${offer.itemId}.name`);
      this.toast = offer.kind === 'SKILL' ? t('piggy.learned', { item }) : t('piggy.ate', { item });
    } catch (error) {
      this.toast = errorText(error);
    }
    this.busy = false;
    this.redraw();
  }

  private render(): HTMLElement[] {
    const player = state.player;
    return [
      el('div', { className: 'wood result-top' }, [
        el('button', {
          className: 'plate',
          text: t('piggy.back'),
          onClick: () => goTo(this, this.from),
        }),
        el('span', { className: 'title piggy-heading', text: t('piggy.title') }),
        el('span', { className: 'spacer' }),
        el('span', { className: 'piggy-secret', text: t('piggy.secret') }),
      ]),
      el('div', { className: 'piggy-left' }, [
        el('img', { className: 'piggy-big', attrs: { src: PIGGY, alt: '' } }),
        el('div', {
          className: 'plate title piggy-balance',
          text: player ? money(player.piggyBalance) : '…',
        }),
        el('div', { className: 'paper piggy-stats' }, [
          stat(t('piggy.wins'), player ? String(player.stats.courtWins) : '…'),
          stat(t('piggy.punishments'), player ? String(player.stats.punishments) : '…', 'bad'),
          stat(t('piggy.best'), player ? money(player.stats.bestSavings) : '…'),
        ]),
      ]),
      this.shop(player),
      ...(this.toast
        ? [el('div', { className: 'paper market-toast piggy-toast', text: this.toast })]
        : []),
    ];
  }

  private shop(player: PlayerView | null): HTMLElement {
    const offers = this.offers ?? [];
    const card = (offer: ShopOffer, withDescription: boolean): HTMLElement => {
      const state = player ? shopButton(offer, player) : 'TOO_POOR';
      const label =
        state === 'OWNED'
          ? t('piggy.owned')
          : state === 'TOO_POOR'
            ? t('piggy.tooPoor')
            : money(offer.price);
      return el('div', { className: `shop-item ${state === 'BUY' ? '' : 'unavailable'}` }, [
        el('div', { className: 'shop-text' }, [
          el('b', { text: g(`shop.${offer.itemId}.name`) }),
          ...(withDescription ? [el('span', { text: g(`shop.${offer.itemId}.description`) })] : []),
        ]),
        el('button', {
          className: state === 'BUY' ? 'plate buy' : 'buy',
          text: label,
          attrs: {
            'aria-label': `${g(`shop.${offer.itemId}.name`)}: ${label}`,
            ...(state === 'BUY' && !this.busy ? {} : { disabled: '' }),
          },
          onClick: () => void this.buy(offer),
        }),
      ]);
    };
    return el('div', { className: 'wood shop' }, [
      el('span', { className: 'title shop-title', text: t('piggy.spend') }),
      el('span', { className: 'shop-note', text: t('piggy.spendNote') }),
      ...offers.filter((o) => o.kind === 'SKILL').map((o) => card(o, true)),
      el(
        'div',
        { className: 'snacks' },
        offers.filter((o) => o.kind === 'SNACK').map((o) => card(o, false)),
      ),
    ]);
  }
}

function stat(label: string, value: string, className = ''): HTMLElement {
  return el('div', { className: 'stat' }, [
    el('span', { text: label }),
    el('b', { className, text: value }),
  ]);
}
