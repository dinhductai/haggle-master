import Phaser from 'phaser';
import { app } from '../app';
import { artFiles, loadArtManifest, type ArtManifest } from '../art/art';
import { loadMemeManifest, MEME_KEYS, type MemeManifest } from '../court/memes';
import { loadGameText, t } from '../i18n/i18n';
import { loadLayout } from '../state/layout';
import { savedLocale } from '../state/settings';
import { state } from '../state/store';
import { el } from '../ui/dom';
import { errorText } from '../ui/errors';

/** Loads game text, the market map, the art and the player, then hands over to the title screen. */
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
      const [, layout, art, memes, player] = await Promise.all([
        loadGameText(fetch.bind(window)),
        loadLayout(fetch.bind(window)),
        loadArtManifest(fetch.bind(window)),
        loadMemeManifest(fetch.bind(window)),
        app.api.me(),
      ]);
      await this.loadTextures(art, memes);
      app.memes = memes;
      state.layout = layout;
      state.art = art;
      state.player = player;
      app.overlay.clear();
      this.scene.start(savedLocale(localStorage) ? 'TitleScene' : 'LanguageScene');
    } catch (error) {
      this.showFailure(error);
    }
  }

  private loadTextures(manifest: ArtManifest, memes: MemeManifest): Promise<void> {
    const files = artFiles(manifest);
    this.load.image(MEME_KEYS.laughImage, memes.laughImage);
    for (const key of ['laughSound', 'judgeSlam', 'beep'] as const) {
      const url = memes[key];
      if (url) this.load.audio(MEME_KEYS[key], url);
    }
    files.images.forEach(({ key, url }) => this.load.image(key, url));
    files.sheets.forEach(({ key, url, frameWidth, frameHeight }) =>
      this.load.spritesheet(key, url, { frameWidth, frameHeight }),
    );
    return new Promise((resolve, reject) => {
      const failed: string[] = [];
      this.load.on(Phaser.Loader.Events.FILE_LOAD_ERROR, (file: Phaser.Loader.File) =>
        failed.push(file.src),
      );
      this.load.once(Phaser.Loader.Events.COMPLETE, () => {
        this.load.removeAllListeners(Phaser.Loader.Events.FILE_LOAD_ERROR);
        if (failed.length > 0) reject(new Error(`Cannot load ${failed.join(', ')}`));
        else resolve();
      });
      this.load.start();
    });
  }

  private showFailure(error: unknown): void {
    const reason = errorText(error);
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
