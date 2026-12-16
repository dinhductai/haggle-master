import Phaser from 'phaser';
import { app } from '../app';
import { loginFailed, loginUrl } from '../api/auth';
import { feetOrigin, frameIndex } from '../art/art';
import { getLocale, t } from '../i18n/i18n';
import { state } from '../state/store';
import { el } from '../ui/dom';
import { errorText } from '../ui/errors';
import { playerLabel } from '../ui/playerLabel';
import { showScreen } from '../ui/screen';
import { settingsPanel } from '../ui/settingsPanel';
import { drawMarket, drawShoppers } from './marketArt';
import { drawTraffic } from './marketEffects';
import { goTo } from '../ui/transition';

/** First screen (mockup 01): Play, Log in or Log out, Piggy bank, Settings. */
export class TitleScene extends Phaser.Scene {
  private settingsOpen = false;
  private confirmLogin = false;
  private starting = false;
  private leaving = false;
  private error: string | null = null;
  private redraw: () => void = () => undefined;

  constructor() {
    super('TitleScene');
  }

  create(): void {
    const { art, layout } = state;
    if (!art || !layout) throw new Error('TitleScene needs the art and the layout from BootScene');
    this.settingsOpen = false;
    this.confirmLogin = false;
    this.starting = false;
    this.leaving = false;
    this.error = null;
    if (loginFailed(window.location.search)) {
      this.error = t('title.loginFailed');
      window.history.replaceState(null, '', window.location.pathname);
    }

    drawMarket(this, art, layout);
    drawShoppers(this, art);
    drawTraffic(this, art);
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
    const player = state.player;
    const busy = this.starting || this.leaving ? { disabled: '' } : {};
    const account =
      player?.kind === 'USER'
        ? el('button', {
            className: 'wood',
            text: t('title.logout'),
            attrs: busy,
            onClick: () => void this.logout(),
          })
        : el('button', {
            className: 'wood',
            text: t('title.login'),
            attrs: busy,
            onClick: () => void this.login(),
          });
    const elements = [
      el('div', { className: 'wood title-board' }, [
        el('span', { className: 'title title-subtitle', text: t('title.subtitle') }),
        el('h1', { className: 'title title-name', text: t('title.name') }),
        el('p', { text: t('title.tagline') }),
        ...(player ? [el('p', { className: 'title-player', text: playerLabel(player) })] : []),
      ]),
      el('div', { className: 'title-menu' }, [
        el('button', {
          className: 'plate title title-play',
          text: t('title.play'),
          attrs: busy,
          onClick: () => void this.play(),
        }),
        account,
        el('button', {
          className: 'wood',
          text: t('title.piggy'),
          onClick: () => goTo(this, 'PiggyScene', { from: 'TitleScene' }),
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
    if (this.confirmLogin) elements.push(this.loginConfirmation());
    return elements;
  }

  /** Asked only when a day is in progress: signing in leaves that day behind (open question 16). */
  private loginConfirmation(): HTMLElement {
    return el('div', { className: 'modal-backdrop' }, [
      el(
        'div',
        {
          className: 'paper login-confirm',
          attrs: { role: 'alertdialog', 'aria-modal': 'true', 'aria-label': t('title.login') },
        },
        [
          el('p', { text: t('title.loginDropsDay') }),
          el('div', { className: 'login-confirm-actions' }, [
            el('button', {
              className: 'plate',
              text: t('title.loginAnyway'),
              onClick: () => this.goToLogin(),
            }),
            el('button', {
              className: 'wood',
              text: t('title.stay'),
              onClick: () => {
                this.confirmLogin = false;
                this.redraw();
              },
            }),
          ]),
        ],
      ),
    ]);
  }

  private async login(): Promise<void> {
    this.leaving = true;
    this.error = null;
    this.redraw();
    try {
      if (await app.api.currentDay()) {
        this.leaving = false;
        this.confirmLogin = true;
        this.redraw();
        return;
      }
      this.goToLogin();
    } catch (error) {
      this.leaving = false;
      this.error = errorText(error);
      this.redraw();
    }
  }

  /** A full page load: the BFF and Keycloak take over, then send the browser back to `/`. */
  private goToLogin(): void {
    window.location.assign(loginUrl(getLocale()));
  }

  private async logout(): Promise<void> {
    this.leaving = true;
    this.error = null;
    this.redraw();
    try {
      window.location.assign(await app.api.logout());
    } catch (error) {
      this.leaving = false;
      this.error = errorText(error);
      this.redraw();
    }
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
      goTo(this, 'HomeScene');
    } catch (error) {
      this.starting = false;
      this.error = errorText(error);
      this.redraw();
    }
  }
}
