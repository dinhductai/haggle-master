import Phaser from 'phaser';
import { t } from '../i18n/i18n';

/** First screen. Buttons (Play, Log in, Piggy bank, Settings) arrive in M2. */
export class TitleScene extends Phaser.Scene {
  constructor() {
    super('TitleScene');
  }

  create(): void {
    const { width, height } = this.scale;

    this.add
      .text(width / 2, height / 2 - 12, t('title.name'), {
        fontFamily: 'monospace',
        fontSize: '24px',
        color: '#f4d06f',
      })
      .setOrigin(0.5);

    this.add
      .text(width / 2, height / 2 + 14, t('title.subtitle'), {
        fontFamily: 'monospace',
        fontSize: '10px',
        color: '#e8e1d5',
      })
      .setOrigin(0.5);
  }
}
