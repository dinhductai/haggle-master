import Phaser from 'phaser';
import type { DayResultView } from '../api/types';
import { app } from '../app';
import { formatClock } from '../i18n/format';
import { g, line, money, t } from '../i18n/i18n';
import { punishmentParts, receiptLines, type ReceiptLine } from '../result/receipt';
import { state } from '../state/store';
import { el } from '../ui/dom';
import { errorText } from '../ui/errors';
import { showScreen } from '../ui/screen';
import { goTo } from '../ui/transition';

const PIG_ICON = '/assets/art/game/piggy.png';

/** Back home (mockups 07a/07b): mom checks the shopping, then the outcome and the piggy bank. */
export class ResultScene extends Phaser.Scene {
  private busy = false;
  private error: string | null = null;
  private redraw: () => void = () => undefined;

  constructor() {
    super('ResultScene');
  }

  private get result(): DayResultView {
    const result = state.result;
    if (!result) throw new Error('ResultScene needs the result of going home');
    return result;
  }

  create(): void {
    const result = this.result;
    if (state.player) state.player = { ...state.player, piggyBalance: result.piggyBalance };
    this.busy = false;
    this.error = null;
    const praised = result.verdict === 'PRAISED';
    this.add.image(0, 0, praised ? 'house-success' : 'house-chase').setOrigin(0);
    // Coming home: a happy tune (and a coin for the piggy bank), or mom shouting and a sad one.
    if (praised) {
      app.sfx.jingle('win');
      if (result.savings > 0) this.time.delayedCall(700, () => app.sfx.coin());
    } else {
      app.sfx.momShout();
      app.sfx.jingle('lose', 0.8);
    }
    this.redraw = showScreen(this, () => this.render());
  }

  private async nextDay(): Promise<void> {
    this.busy = true;
    this.error = null;
    this.redraw();
    try {
      state.day = await app.api.startDay();
      state.result = null;
      goTo(this, 'HomeScene');
    } catch (error) {
      this.busy = false;
      this.error = errorText(error);
      this.redraw();
    }
  }

  private render(): HTMLElement[] {
    const result = this.result;
    const praised = result.verdict === 'PRAISED';
    const gain =
      result.savings > 0
        ? [
            el('b', {
              className: 'gain',
              text: t('result.gain', { amount: money(result.savings) }),
            }),
          ]
        : [];
    const disabled = this.busy ? { disabled: '' } : {};
    const actions = [
      ...(praised
        ? [
            el('button', {
              className: 'plate',
              text: t('result.openPiggy'),
              attrs: disabled,
              onClick: () => goTo(this, 'PiggyScene', { from: 'ResultScene' }),
            }),
          ]
        : []),
      el('button', {
        className: praised ? 'plate quiet' : 'plate',
        text: t('result.nextDay'),
        attrs: disabled,
        onClick: () => void this.nextDay(),
      }),
    ];
    return [
      el('div', { className: 'wood result-top' }, [
        el('div', {
          className: 'plate title',
          text: t('result.home', { time: formatClock(result.arrival) }),
        }),
        el('span', { className: 'spacer' }),
        el('div', { className: 'plate piggy-plate' }, [
          el('img', { attrs: { src: PIG_ICON, alt: '' } }),
          t('result.piggy', { balance: money(result.piggyBalance) }),
          ...gain,
        ]),
      ]),
      el('div', {
        className: `paper bubble ${praised ? 'mom-praised' : 'mom-punished'}`,
        text: line(result.momLine),
      }),
      el('div', {
        className: `paper bubble ${praised ? 'kid-praised' : 'kid-punished'}`,
        text: t(praised ? 'result.kidHehe' : 'result.kidSorry'),
      }),
      this.receipt(result, praised),
      el('div', { className: 'wood result-bottom' }, [
        el('div', { className: 'result-summary' }, [
          el('span', {
            className: `title ${praised ? 'outcome-good' : 'outcome-bad'}`,
            text: t(praised ? 'result.outcomePraised' : 'result.outcome', {
              outcome: g(`outcomes.${result.outcome}`),
              amount: money(result.savings),
            }),
          }),
          el('span', { text: this.summary(result, praised) }),
        ]),
        ...actions,
      ]),
      ...(this.error ? [el('div', { className: 'paper market-toast', text: this.error })] : []),
    ];
  }

  private receipt(result: DayResultView, praised: boolean): HTMLElement {
    const lines = receiptLines(result);
    const rows = lines.map((l) => this.row(l, praised));
    if (praised) {
      rows.push(
        el('div', { className: 'row last' }, [
          el('span', {
            text: t('result.declared', {
              market: money(result.totalMarket),
              change: money(result.changeToMom),
            }),
          }),
          el('b', { text: t('result.hidden', { amount: money(result.savings) }) }),
        ]),
      );
    }
    const footer = praised
      ? []
      : [
          el('span', {
            className: 'receipt-note',
            text: t('result.marketPrices', {
              prices: lines
                .map((l) => `${g(`items.${l.itemId}.name`)} ${money(l.marketPrice)}`)
                .join(' · '),
            }),
          }),
          el('span', {
            className: 'receipt-note',
            text: t('result.change', { change: money(result.changeToMom) }),
          }),
        ];
    return el('div', { className: `paper receipt ${praised ? 'praised' : 'punished'}` }, [
      el('span', {
        className: 'title receipt-title',
        text: t(praised ? 'result.checkPraised' : 'result.checkPunished'),
      }),
      el('div', { className: 'receipt-rows' }, rows),
      ...footer,
    ]);
  }

  private row(l: ReceiptLine, praised: boolean): HTMLElement {
    const item = g(`items.${l.itemId}.name`);
    const text =
      l.pricePaid === null
        ? t('result.lineMissing', { item })
        : t(praised ? 'result.lineCompared' : 'result.line', {
            item,
            paid: money(l.pricePaid),
            market: money(l.marketPrice),
          });
    return el('div', { className: 'row' }, [
      el('span', { text }),
      el('b', {
        className: l.mark === 'SAVED' || l.mark === 'FAIR' ? 'good' : 'bad',
        text: t(`result.mark.${l.mark}`, { amount: money(l.difference) }),
      }),
    ]);
  }

  private summary(result: DayResultView, praised: boolean): string {
    const stolen =
      result.lostToPickpocket > 0
        ? t(praised ? 'result.pickpocketedPraised' : 'result.pickpocketed', {
            amount: money(result.lostToPickpocket),
          })
        : null;
    if (praised) {
      const note =
        result.savings > 0
          ? t('result.praisedNote', {
              change: money(result.changeToMom),
              savings: money(result.savings),
            })
          : t('result.noSavings');
      return stolen ? `${note} ${stolen}` : note;
    }
    const parts = punishmentParts(result);
    const sentences = [];
    if (parts.overpaidBy > 0)
      sentences.push(t('result.overpaid', { amount: money(parts.overpaidBy) }));
    if (parts.missing.length > 0) {
      sentences.push(
        t('result.missing', { items: parts.missing.map((id) => g(`items.${id}.name`)).join(', ') }),
      );
    }
    if (parts.late) sentences.push(t('result.late'));
    if (stolen) sentences.push(stolen);
    return sentences.join(' ');
  }
}
