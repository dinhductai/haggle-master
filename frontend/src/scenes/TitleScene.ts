import Phaser from 'phaser';
import { app } from '../app';
import { feetOrigin, frameIndex } from '../art/art';
import { t } from '../i18n/i18n';
import { state } from '../state/store';
import { el } from '../ui/dom';
import { errorText } from '../ui/errors';
import { showScreen } from '../ui/screen';
import { settingsPanel } from '../ui/settingsPanel';
import { drawMarket } from './marketArt';

/** First screen (mockup 01): Play, Log in, Piggy bank, Settings. */
export class TitleScene extends Phaser.Scene {
  private settingsOpen = false;
  private starting = false;
  private error: string | null = null;
  private redraw: () => void = () => undefined;

  constructor() {
    super('TitleScene');
  }

  create(): void {
    const { art, layout } = state;
    if (!art || !layout) throw new Error('TitleScene needs the art and the layout from BootScene');
    this.settingsOpen = false;
    this.starting = false;
    this.error = null;

    drawMarket(this, art, layout);
    const shade = this.add.graphics();
    shade.fillGradientStyle(0x2a1d18, 0x2a1d18, 0x2a1d18, 0x2a1d18, 0.35, 0.35, 0.9, 0.9);
    shade.fillRect(0, 0, 320, 180);
    const kid = art.sheets.kid;
    if (kid) {
      const origin = feetOrigin(kid);
      this.add
        .sprite(56, 156, 'kid', frameIndex(art, 'kid', 'happy'))
        .setOrigin(origin.x, origin.y)
        .setScale(2);
    }

    this.redraw = showScreen(this, () => this.render());
  }

  private render(): HTMLElement[] {
    const soon = { disabled: '', title: t('title.soon') };
    const elements = [
      el('div', { className: 'wood title-board' }, [
        el('span', { className: 'title title-subtitle', text: t('title.subtitle') }),
        el('h1', { className: 'title title-name', text: t('title.name') }),
        el('p', { text: t('title.tagline') }),
      ]),
      el('div', { className: 'title-menu' }, [
        el('button', {
          className: 'plate title title-play',
          text: t('title.play'),
          attrs: this.starting ? { disabled: '' } : {},
          onClick: () => void this.play(),
        }),
        el('button', { className: 'wood', text: t('title.login'), attrs: soon }),
        el('button', {
          className: 'wood',
          text: t('title.piggy'),
          onClick: () => this.scene.start('PiggyScene', { from: 'TitleScene' }),
        }),
        el('button', {
          className: 'wood',
          text: t('title.settings'),
          onClick: () => this.toggleSettings(true),
        }),
        ...(this.error ? [el('p', { className: 'paper toast', text: this.error })] : []),
      ]),
      el('div', { className: 'speech', text: t('title.kidLine') }),
      el('span', { className: 'title-hint', text: t('title.controls') }),
    ];
    if (this.settingsOpen) elements.push(settingsPanel(() => this.toggleSettings(false)));
    return elements;
  }

  private toggleSettings(open: boolean): void {
    this.settingsOpen = open;
    this.redraw();
  }

  private async play(): Promise<void> {
    this.starting = true;
    this.error = null;
    this.redraw();
    try {
      state.day = await app.api.startDay();
      this.scene.start('HomeScene');
    } catch (error) {
      this.starting = false;
      this.error = errorText(error);
      this.redraw();
    }
  }
}
