import Phaser from 'phaser';
import { g, line, t } from '../i18n/i18n';
import { state } from '../state/store';
import { el } from '../ui/dom';
import { showScreen } from '../ui/screen';

/** Placeholder until F2-05: the home scene for the verdict, the outcome and mom's line. */
export class ResultScene extends Phaser.Scene {
  constructor() {
    super('ResultScene');
  }

  create(): void {
    const result = state.result;
    if (!result) throw new Error('ResultScene needs the result of going home');
    this.add
      .image(0, 0, result.verdict === 'PRAISED' ? 'house-success' : 'house-chase')
      .setOrigin(0);
    showScreen(this, () => [
      el('div', { className: 'paper dialogue' }, [
        el('div', {
          className: 'plate title dialogue-name',
          text: g(`outcomes.${result.outcome}`),
        }),
        el('p', { text: line(result.momLine) }),
        el('div', { className: 'dialogue-choices' }, [
          el('button', {
            className: 'plate',
            text: t('result.back'),
            onClick: () => {
              state.day = null;
              state.result = null;
              this.scene.start('TitleScene');
            },
          }),
        ]),
      ]),
    ]);
  }
}
