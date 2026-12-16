import Phaser from 'phaser';
import { ApiError } from '../api/api';
import type { CourtActionResult, CourtSessionView, LineRef } from '../api/types';
import { app } from '../app';
import { animFrame } from '../art/anim';
import { feetOrigin, frameIndex, type ArtManifest } from '../art/art';
import { splitBeep } from '../court/beep';
import { effectsFor, type CourtEffects } from '../court/effects';
import { MEME_KEYS } from '../court/memes';
import { openingOffer, parseOffer, stepOffer } from '../court/offer';
import { formatClock } from '../i18n/format';
import { g, line, money, t, type MessageKey } from '../i18n/i18n';
import { state } from '../state/store';
import { el } from '../ui/dom';
import { errorText } from '../ui/errors';
import { fitFontSize } from '../ui/fit';
import { settingsButton } from '../ui/marketHud';
import { showScreen } from '../ui/screen';
import { settingsPanel } from '../ui/settingsPanel';
import { goTo } from '../ui/transition';

/** Dignity a session starts with (docs/03-domain-rules.md section 4). */
const MAX_DIGNITY = 2;
/** Text width inside a complaint button on the 1280x720 board, and its usual font size. */
const COMPLAINT_WIDTH = 375;
const COMPLAINT_FONT = 21;
/** Complaints that fit the usual board (two columns, four rows); more make the board taller. */
const COMPLAINTS_PER_BOARD = 8;
const SCALE = 2; // the courtroom is drawn at 160x90 and shown twice as big
const CAT_COLOURS = [0, 1, 2, 2, 3, 0]; // colour per balcony seat, as in the generated art

type Mode = 'normal' | 'ridicule' | 'sold' | 'banned';
type Pose = Pick<
  CourtEffects,
  'catsLaugh' | 'judgeSlam' | 'heartLost' | 'objection' | 'sellerPose'
>;

interface Note {
  key: MessageKey;
  params: Record<string, string | number>;
}

/** The courtroom (mockups 04-06): complaints, offers, the judge and the laughing cats. */
export class CourtScene extends Phaser.Scene {
  private art!: ArtManifest;
  private mode: Mode = 'normal';
  private offer = 0;
  private note: Note | null = null;
  private sellerLine: LineRef | null = null;
  private judgeLine: LineRef | null = null;
  private heartLost = false;
  private objection = false;
  private busy = false;
  private settingsOpen = false;
  /** Price actually paid, from the purchase; the ask stays where it was when an offer is taken. */
  private paid: number | null = null;
  private toast: string | null = null;
  private redraw: () => void = () => undefined;
  private cats: Phaser.GameObjects.Sprite[] = [];
  private judge!: Phaser.GameObjects.Sprite;
  private kid!: Phaser.GameObjects.Sprite;
  private seller!: Phaser.GameObjects.Sprite;
  private current: Pose = calm();

  constructor() {
    super('CourtScene');
  }

  private get session(): CourtSessionView {
    const session = state.session;
    if (!session) throw new Error('CourtScene needs a session from entering a stall');
    return session;
  }

  create(): void {
    const art = state.art;
    if (!art) throw new Error('CourtScene needs the art from BootScene');
    this.art = art;
    const session = this.session;
    this.mode =
      session.status === 'BANNED' ? 'banned' : session.status === 'BOUGHT' ? 'sold' : 'normal';
    this.offer = openingOffer(session.currentAsk);
    this.note = null;
    this.current = calm();
    this.sellerLine = session.lastSellerLine;
    this.judgeLine = null;
    this.heartLost = false;
    this.objection = false;
    this.busy = false;
    this.settingsOpen = false;
    this.paid = null;
    this.toast = null;

    this.drawRoom();
    this.bindKeys();
    this.redraw = showScreen(this, () => this.render());
  }

  // ---- Phaser: the room and the people in it ----

  private person(
    sheet: string,
    x: number,
    feetY: number,
    frame: string,
  ): Phaser.GameObjects.Sprite {
    const info = this.art.sheets[sheet]!;
    const origin = feetOrigin(info);
    return this.add
      .sprite(x * SCALE, (feetY + 1) * SCALE, sheet, frameIndex(this.art, sheet, frame))
      .setOrigin(origin.x, origin.y)
      .setScale(SCALE);
  }

  private drawRoom(): void {
    const court = this.art.court;
    this.add.image(0, 0, 'court-back').setOrigin(0).setScale(SCALE);
    this.cats = court.cats.xs.map((x, i) =>
      this.person('cats', x, court.cats.feetY, `${CAT_COLOURS[i] ?? 0}-idle`),
    );
    this.judge = this.person('judge', court.judge.x, court.judge.feetY, 'idle');
    this.kid = this.person('kid', court.kid.x, court.kid.feetY, 'idle');
    this.seller = this.person(
      `sellers/${this.session.sellerId}`,
      court.seller.x,
      court.seller.feetY,
      'idle',
    );
    this.add.image(0, 0, 'court-front').setOrigin(0).setScale(SCALE);
    if (this.mode === 'banned') this.pose(effectsForBanned());
  }

  private pose(effects: Pose): void {
    this.current = effects;
    this.animate(this.time.now);
  }

  override update(time: number): void {
    if (this.judge) this.animate(time);
  }

  /** The people in the room keep moving in their pose: breathing, shaking a finger, sobbing. */
  private animate(time: number): void {
    const effects = this.current;
    this.cats.forEach((cat, i) =>
      cat.setFrame(
        frameIndex(
          this.art,
          'cats',
          `${CAT_COLOURS[i] ?? 0}-${effects.catsLaugh ? 'laugh' : 'idle'}`,
        ),
      ),
    );
    const frame = (sheet: string, pose: string, offset: number): number =>
      frameIndex(this.art, sheet, animFrame(this.art.sheets[sheet]!, pose, time, offset));
    this.judge.setFrame(frame('judge', effects.judgeSlam ? 'angry' : 'idle', 0));
    const kidPose = effects.heartLost ? 'cry' : effects.objection ? 'point' : 'idle';
    this.kid.setFrame(frame('kid', kidPose, 600));
    this.seller.setFrame(frame(`sellers/${this.session.sellerId}`, effects.sellerPose, 300));
  }

  private bindKeys(): void {
    const keyboard = this.input.keyboard!;
    keyboard.on('keydown', (event: KeyboardEvent) => {
      if (this.mode !== 'normal' || this.busy || this.settingsOpen) return;
      if (event.target instanceof HTMLInputElement) {
        // Typing an amount: arrows move the caret, Enter offers what is typed.
        if (event.key !== 'Enter') return;
        this.typeOffer(event.target.value);
        void this.act('offer');
      } else if (event.key === 'ArrowLeft' || event.key === 'ArrowRight') {
        this.step(event.key === 'ArrowRight' ? 1 : -1, event.shiftKey);
      } else if (event.key === 'Enter') {
        void this.act('offer');
      }
    });
  }

  // ---- Actions ----

  private typeOffer(text: string): void {
    const parsed = parseOffer(text);
    if (parsed !== null) this.offer = Math.min(parsed, this.session.currentAsk);
  }

  private step(direction: 1 | -1, big: boolean): void {
    this.offer = stepOffer(this.offer, direction, big, this.session.currentAsk);
    this.redraw();
  }

  private async act(kind: 'offer' | 'accept' | { complaint: string }): Promise<void> {
    if (this.busy || this.mode !== 'normal') return;
    const before = this.session;
    const amount = this.offer;
    this.busy = true;
    this.toast = null;
    this.redraw();
    try {
      const result =
        kind === 'offer'
          ? await app.api.offer(before.sessionId, amount)
          : kind === 'accept'
            ? await app.api.accept(before.sessionId)
            : await app.api.complain(before.sessionId, kind.complaint);
      this.show(result, before, amount, typeof kind === 'object' ? kind.complaint : null);
    } catch (error) {
      if (error instanceof ApiError && error.code === 'DEADLINE_PASSED') {
        // Mom is calling: the market refreshes the day and shows the deadline dialog.
        this.backToMarket();
        return;
      }
      this.toast = errorText(error);
    }
    this.busy = false;
    this.redraw();
  }

  private show(
    result: CourtActionResult,
    before: CourtSessionView,
    amount: number,
    complaint: string | null,
  ): void {
    state.session = result.session;
    this.paid = result.purchase?.pricePaid ?? null;
    const effects = effectsFor(result);
    this.sellerLine = result.reaction.sellerLine;
    this.judgeLine = effects.judgeSlam ? result.reaction.judgeLine : null;
    this.heartLost = effects.heartLost;
    this.note = {
      key: effects.banned ? 'court.note.noDignity' : (`court.note.${result.outcome}` as MessageKey),
      params: {
        amount: money(amount),
        complaint: complaint ? g(`complaints.${complaint}`) : '',
        before: money(before.currentAsk),
        after: money(result.session.currentAsk),
        dignity: result.session.dignity,
      },
    };
    this.pose(effects);
    this.playSounds(effects);

    if (effects.meme) this.mode = 'ridicule';
    else if (effects.sold) this.mode = 'sold';
    else if (effects.banned) this.mode = 'banned';
    if (effects.objection) {
      this.objection = true;
      this.cameras.main.shake(300, 0.01);
      this.time.delayedCall(1200, () => {
        this.objection = false;
        this.redraw();
      });
    }
    if (result.outcome === 'OFFER_COUNTERED' || result.outcome === 'OFFER_FINAL') {
      this.offer = Math.min(this.offer, result.session.currentAsk);
    }
  }

  private playSounds(effects: CourtEffects): void {
    const play = (key: string, fallback: () => void): void => {
      if (this.cache.audio.exists(key)) this.sound.play(key);
      else fallback();
    };
    if (effects.meme) play(MEME_KEYS.laughSound, () => app.sfx.laugh());
    if (effects.judgeSlam) {
      play(MEME_KEYS.judgeSlam, () => app.sfx.gavel());
      if (!app.settings.uncensored) {
        this.time.delayedCall(450, () => play(MEME_KEYS.beep, () => app.sfx.beep()));
      }
    }
    if (effects.objection) app.sfx.objection();
    if (effects.sold) {
      app.sfx.gavel();
      this.time.delayedCall(300, () => app.sfx.coin());
    }
  }

  private continueAfterRidicule(): void {
    this.mode = this.session.status === 'BANNED' ? 'banned' : 'normal';
    this.pose(this.mode === 'banned' ? effectsForBanned() : calm());
    this.judgeLine = null;
    this.heartLost = false;
    this.redraw();
  }

  private backToMarket(): void {
    state.session = null;
    goTo(this, 'MarketScene');
  }

  private async leave(): Promise<void> {
    if (this.busy) return;
    this.busy = true;
    this.redraw();
    try {
      state.day = await app.api.leave(this.session.sessionId);
      this.backToMarket();
    } catch (error) {
      this.busy = false;
      this.toast = errorText(error);
      this.redraw();
    }
  }

  private async goHome(): Promise<void> {
    if (this.busy) return;
    this.busy = true;
    this.redraw();
    try {
      state.result = await app.api.goHome(this.session.dayId);
      state.session = null;
      goTo(this, 'ResultScene');
    } catch (error) {
      this.busy = false;
      this.toast = errorText(error);
      this.redraw();
    }
  }

  // ---- Interface ----

  private render(): HTMLElement[] {
    const session = this.session;
    const elements: HTMLElement[] = [this.hearts(session), ...this.header(session)];
    if (this.mode === 'normal') {
      elements.push(...this.tags(session), ...this.panels(session));
      if (this.objection)
        elements.push(el('div', { className: 'objection title', text: t('court.objection') }));
    } else if (this.mode === 'ridicule') {
      elements.push(...this.ridicule());
    } else if (this.mode === 'sold') {
      elements.push(this.soldDialog(session));
    } else {
      elements.push(this.bannedDialog(session));
    }
    if (this.toast) elements.push(el('div', { className: 'paper market-toast', text: this.toast }));
    if (this.settingsOpen) {
      elements.push(
        settingsPanel(() => {
          this.settingsOpen = false;
          this.redraw();
        }),
      );
    }
    return elements;
  }

  private hearts(session: CourtSessionView): HTMLElement {
    const hearts = Array.from({ length: MAX_DIGNITY }, (_, i) => {
      const kind = i < session.dignity ? 'full' : 'broken';
      return el('img', {
        className: 'heart',
        attrs: { src: `/assets/art/game/heart-${kind}.png`, alt: '' },
      });
    });
    return el(
      'div',
      {
        className: 'wood court-hearts',
        attrs: { 'aria-label': `${t('court.dignity')} ${session.dignity}/${MAX_DIGNITY}` },
      },
      [el('span', { className: 'title', text: t('court.dignity') }), ...hearts],
    );
  }

  private header(session: CourtSessionView): HTMLElement[] {
    const item = t('home.listItem', {
      name: g(`items.${session.itemId}.name`),
      quantity: g(`items.${session.itemId}.quantity`),
    });
    return [
      el('div', { className: 'plate title court-title', text: t('court.title', { item }) }),
      el('div', { className: 'wood court-status' }, [
        el('div', { className: 'plate', text: formatClock(session.clock) }),
        el('div', {
          className: 'plate',
          text: t('court.ask', { amount: money(session.currentAsk) }),
        }),
        settingsButton(() => {
          this.settingsOpen = true;
          this.redraw();
        }),
      ]),
    ];
  }

  private tags(session: CourtSessionView): HTMLElement[] {
    const tags = [
      el('div', {
        className: 'plate name-tag',
        text: t('court.judge'),
        style: { left: '568px', top: '228px' },
      }),
      el('div', {
        className: 'plate name-tag',
        text: t('court.you'),
        style: { left: '122px', top: '404px' },
      }),
      el('div', {
        className: 'plate name-tag seller-tag',
        text: g(`sellers.${session.sellerId}.name`),
        style: { left: '1010px', top: '404px' },
      }),
    ];
    if (this.sellerLine)
      tags.push(el('div', { className: 'paper seller-bubble', text: line(this.sellerLine) }));
    if (this.note)
      tags.push(
        el('div', { className: 'paper court-note', text: t(this.note.key, this.note.params) }),
      );
    return tags;
  }

  private panels(session: CourtSessionView): HTMLElement[] {
    const disabled = this.busy ? { disabled: '' } : {};
    const tall = session.complaints.length > COMPLAINTS_PER_BOARD;
    const complaints = el('div', { className: `paper complaints${tall ? ' tall' : ''}` }, [
      el('div', { className: 'complaints-title title', text: t('court.objectionPanel') }),
      el(
        'div',
        { className: 'complaints-grid' },
        session.complaints.map(({ id, used }) => {
          const text = used
            ? `✓ ${t('court.used', { complaint: g(`complaints.${id}`) })}`
            : g(`complaints.${id}`);
          return el('button', {
            className: used ? 'complaint used' : 'plate complaint',
            text,
            style: { fontSize: `${fitFontSize(text, COMPLAINT_WIDTH, COMPLAINT_FONT)}px` },
            attrs: { title: text, ...(used ? { disabled: '' } : disabled) },
            onClick: () => void this.act({ complaint: id }),
          });
        }),
      ),
      el('span', { className: 'complaints-hint', text: t('court.hint') }),
    ]);

    const input = el('input', {
      className: 'paper offer-input',
      attrs: { inputmode: 'numeric', 'aria-label': t('court.offerInput') },
    });
    input.value = money(this.offer);
    input.addEventListener('change', () => {
      this.typeOffer(input.value);
      this.redraw();
    });

    const offer = el('div', { className: 'wood offer-panel' }, [
      el('div', { className: 'offer-row' }, [
        el('button', {
          className: 'plate',
          text: '◄',
          attrs: { 'aria-label': t('court.less'), ...disabled },
          onClick: (event) => this.step(-1, (event as MouseEvent).shiftKey),
        }),
        input,
        el('button', {
          className: 'plate',
          text: '►',
          attrs: { 'aria-label': t('court.more'), ...disabled },
          onClick: (event) => this.step(1, (event as MouseEvent).shiftKey),
        }),
      ]),
      el('button', {
        className: 'plate offer-submit',
        text: t('court.offer', { amount: money(this.offer) }),
        attrs: disabled,
        onClick: () => void this.act('offer'),
      }),
      el('div', { className: 'offer-row' }, [
        el('button', {
          className: 'plate',
          text: t('court.accept', { amount: money(session.currentAsk) }),
          attrs: disabled,
          onClick: () => void this.act('accept'),
        }),
        el('button', {
          className: 'plate quiet',
          text: t('court.leave'),
          attrs: disabled,
          onClick: () => void this.leave(),
        }),
      ]),
    ]);
    return [complaints, offer];
  }

  private judgeText(ref: LineRef): HTMLElement {
    const beep = app.settings.uncensored ? g('dialogue.beepWord') : null;
    return el(
      'span',
      { className: 'judge-line title' },
      splitBeep(line(ref)).map((part) =>
        'text' in part
          ? part.text
          : (beep ?? el('span', { className: 'beep', text: t('court.beep') })),
      ),
    );
  }

  private ridicule(): HTMLElement[] {
    const elements: HTMLElement[] = [
      el('div', { className: 'ridicule-dim' }),
      el('div', { className: 'meme-box' }, [
        el('img', { attrs: { src: app.memes.laughImage, alt: '' } }),
      ]),
      el('span', {
        className: 'ha title',
        text: t('court.ha'),
        style: { left: '200px', top: '170px' },
      }),
      el('span', {
        className: 'ha title',
        text: t('court.ha'),
        style: { left: '600px', top: '330px' },
      }),
    ];
    if (this.heartLost)
      elements.push(el('span', { className: 'dignity-lost title', text: t('court.dignityLost') }));
    if (this.judgeLine) {
      elements.push(
        el('div', { className: 'judge-box' }, [
          el('span', { className: 'judge-says', text: t('court.judgeSays') }),
          this.judgeText(this.judgeLine),
        ]),
      );
    }
    elements.push(
      el('div', { className: 'paper record' }, [
        el('p', { text: this.note ? t(this.note.key, this.note.params) : '' }),
        el('button', {
          className: 'plate',
          text: t('court.continue'),
          attrs: { autofocus: '' },
          onClick: () => this.continueAfterRidicule(),
        }),
      ]),
    );
    return elements;
  }

  private soldDialog(session: CourtSessionView): HTMLElement {
    return el('div', { className: 'modal-backdrop' }, [
      el('div', { className: 'paper verdict' }, [
        el('span', { className: 'stamp sold title', text: t('court.sold') }),
        ...(this.sellerLine
          ? [el('div', { className: 'rumour', text: line(this.sellerLine) })]
          : []),
        el('p', {
          text: t('court.soldNote', {
            item: g(`items.${session.itemId}.name`),
            amount: money(this.paid ?? session.currentAsk),
          }),
        }),
        el('button', {
          className: 'plate',
          text: t('court.backToMarket'),
          onClick: () => this.backToMarket(),
        }),
      ]),
    ]);
  }

  private bannedDialog(session: CourtSessionView): HTMLElement {
    const disabled = this.busy ? { disabled: '' } : {};
    return el('div', { className: 'modal-backdrop dark' }, [
      el('div', { className: 'paper verdict' }, [
        el('span', { className: 'verdict-title title', text: t('court.verdict') }),
        el('span', { className: 'stamp title', text: t('court.noSale') }),
        el('p', { text: t('court.bannedText', { seller: g(`sellers.${session.sellerId}.name`) }) }),
        el('div', { className: 'rumour', text: t('court.bannedRumour') }),
        el('div', { className: 'verdict-actions' }, [
          el('button', {
            className: 'plate',
            text: t('court.backToMarket'),
            onClick: () => this.backToMarket(),
          }),
          el('button', {
            className: 'plate quiet',
            text: t('court.goHome'),
            attrs: disabled,
            onClick: () => void this.goHome(),
          }),
        ]),
      ]),
    ]);
  }
}

function calm() {
  return {
    catsLaugh: false,
    judgeSlam: false,
    heartLost: false,
    objection: false,
    sellerPose: 'idle' as const,
  };
}

function effectsForBanned() {
  return { ...calm(), catsLaugh: true, sellerPose: 'point' as const };
}
