import Phaser from 'phaser';
import { app } from '../app';
import { g, t } from '../i18n/i18n';
import { state } from '../state/store';
import { el } from '../ui/dom';
import { errorText } from '../ui/errors';
import { showScreen } from '../ui/screen';

/** Placeholder until F2-04: shows the courtroom and lets the player walk away. */
export class CourtScene extends Phaser.Scene {
  private error: string | null = null;

  constructor() {
    super('CourtScene');
  }

  create(): void {
    const session = state.session;
    if (!session) throw new Error('CourtScene needs a session from entering a stall');
    this.error = null;
    this.add.image(0, 0, 'court-back').setOrigin(0).setScale(2);
    this.add.image(0, 0, 'court-front').setOrigin(0).setScale(2);
    const redraw = showScreen(this, () => [
      el('div', { className: 'centered paper court-placeholder' }, [
        el('h2', {
          className: 'title',
          text: t('court.placeholder', { item: g(`items.${session.itemId}.name`) }),
        }),
        el('p', { text: t('court.placeholderNote') }),
        ...(this.error ? [el('p', { text: this.error })] : []),
        el('button', {
          className: 'plate',
          text: t('court.leave'),
          onClick: () => {
            app.api
              .leave(session.sessionId)
              .then((day) => {
                state.day = day;
                state.session = null;
                this.scene.start('MarketScene');
              })
              .catch((error: unknown) => {
                this.error = errorText(error);
                redraw();
              });
          },
        }),
      ]),
    ]);
  }
}
