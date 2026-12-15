import Phaser from 'phaser';
import { ApiError } from '../api/api';
import { app } from '../app';
import { loadGameText, t, type MessageKey } from '../i18n/i18n';
import { loadLayout } from '../state/layout';
import { state } from '../state/store';
import { el } from '../ui/dom';

/** Loads game text, the market map and the player, then hands over to the title screen. */
export class BootScene extends Phaser.Scene {
  constructor() {
    super('BootScene');
  }

  create(): void {
    void this.loadAll();
  }

  private async loadAll(): Promise<void> {
    app.overlay.show(el('div', { className: 'centered', text: t('boot.loading') }));
    try {
      const [, layout, player] = await Promise.all([
        loadGameText(fetch.bind(window)),
        loadLayout(fetch.bind(window)),
        app.api.me(),
      ]);
      state.layout = layout;
      state.player = player;
      app.overlay.clear();
      this.scene.start('TitleScene');
    } catch (error) {
      this.showFailure(error);
    }
  }

  private showFailure(error: unknown): void {
    const reason =
      error instanceof ApiError
        ? t(`error.${error.code}` as MessageKey)
        : error instanceof Error
          ? error.message
          : String(error);
    app.overlay.show(
      el('div', { className: 'centered paper', style: { padding: '24px', width: '760px' } }, [
        el('p', { text: t('boot.failed', { reason }) }),
        el('button', {
          className: 'plate',
          text: t('boot.retry'),
          onClick: () => void this.loadAll(),
        }),
      ]),
    );
  }
}
