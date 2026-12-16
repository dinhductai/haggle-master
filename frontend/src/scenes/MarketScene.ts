import Phaser from 'phaser';
import { ApiError } from '../api/api';
import { app } from '../app';
import { animFrame } from '../art/anim';
import { footfall } from '../audio/music';
import { feetOrigin, frameIndex, type ArtManifest } from '../art/art';
import { g, line, money, t } from '../i18n/i18n';
import { eventNotes, type EventNote } from '../market/events';
import { floorAtY, planPath, positionPoint, stairsEndAt, stallAt, toScreen } from '../market/path';
import { deadlinePassed, enterChoices, tickerParts } from '../market/stalls';
import { Walker } from '../market/walker';
import type { MarketLayout } from '../state/layout';
import { state } from '../state/store';
import { el } from '../ui/dom';
import { errorText } from '../ui/errors';
import { bottomBar, marketHud } from '../ui/marketHud';
import { showScreen } from '../ui/screen';
import { settingsPanel } from '../ui/settingsPanel';
import { DEPTH, drawMarket, drawShoppers } from './marketArt';
import { drawDayEffects, drawTraffic } from './marketEffects';
import { goTo } from '../ui/transition';

const WALK_SPEED = 48; // game pixels per second, only for drawing
const BOARD = 4; // interface board pixels per game pixel
const BUBBLE_HALF = 190; // half the widest callout or prompt, in board pixels

/** Keeps a centred bubble inside the 1280px board. */
const bubbleX = (x: number): string =>
  `${Math.min(1280 - BUBBLE_HALF, Math.max(BUBBLE_HALF, x))}px`;
const SELLER_OFFSET = 450; // ms between neighbouring sellers' breaths

type Modal =
  | { kind: 'choose'; stallId: string; items: string[] }
  | { kind: 'deadline' }
  | { kind: 'settings' }
  | { kind: 'events'; notes: EventNote[]; then: 'CourtScene' | 'ResultScene' }
  | null;

/** Walking the market, entering stalls and going home (docs/06-frontend.md, MarketScene). */
export class MarketScene extends Phaser.Scene {
  private art!: ArtManifest;
  private layout!: MarketLayout;
  private walker!: Walker;
  private kid!: Phaser.GameObjects.Sprite;
  private floor = 'ground';
  private targetFloor = 'ground';
  private nearStall: string | undefined;
  private kidFrame = 'idle';
  private sellers = new Map<string, Phaser.GameObjects.Sprite>();
  private modal: Modal = null;
  private toast: string | null = null;
  private listOpen = false;
  private busy = false;
  private redraw: () => void = () => undefined;
  private keys!: Record<
    'left' | 'right' | 'up' | 'down' | 'a' | 'd' | 'w' | 's' | 'e',
    Phaser.Input.Keyboard.Key
  >;

  constructor() {
    super('MarketScene');
  }

  create(): void {
    const { art, layout } = state;
    if (!art || !layout) throw new Error('MarketScene needs the art and the layout from BootScene');
    this.art = art;
    this.layout = layout;
    this.modal = null;
    this.toast = null;
    this.listOpen = false;
    this.busy = true;
    void this.refreshThenBuild();
  }

  /** The day may have changed in court; draw from the server's latest copy. */
  private async refreshThenBuild(): Promise<void> {
    try {
      const day = await app.api.currentDay();
      if (!day || day.status !== 'SHOPPING') {
        goTo(this, 'TitleScene');
        return;
      }
      state.day = day;
    } catch (error) {
      this.toast = errorText(error);
      if (!state.day) return;
    }
    this.build();
  }

  private build(): void {
    const day = state.day!;
    const banned = new Set(day.stalls.filter((s) => s.banned).map((s) => s.stallId));
    this.sellers = drawMarket(this, this.art, this.layout, banned);
    drawShoppers(this, this.art);
    drawDayEffects(this, this.layout, day, state.player?.skills.includes('SHARP_EYE') ?? false);
    drawTraffic(this, this.art);
    app.sfx.startAmbience(day.weather === 'RAINY');
    this.events.once('shutdown', () => app.sfx.stopAmbience());

    const start = positionPoint(this.layout, day.position);
    this.floor = start.floor;
    this.targetFloor = start.floor;
    this.walker = new Walker(toScreen(this.layout, start), WALK_SPEED);
    const sheet = this.art.sheets.kid!;
    const origin = feetOrigin(sheet);
    this.kid = this.add
      .sprite(0, 0, 'kid', frameIndex(this.art, 'kid', 'idle'))
      .setOrigin(origin.x, origin.y)
      .setDepth(DEPTH.player);

    const keyboard = this.input.keyboard!;
    const K = Phaser.Input.Keyboard.KeyCodes;
    this.keys = {
      left: keyboard.addKey(K.LEFT),
      right: keyboard.addKey(K.RIGHT),
      up: keyboard.addKey(K.UP),
      down: keyboard.addKey(K.DOWN),
      a: keyboard.addKey(K.A),
      d: keyboard.addKey(K.D),
      w: keyboard.addKey(K.W),
      s: keyboard.addKey(K.S),
      e: keyboard.addKey(K.E),
    };
    this.input.on(Phaser.Input.Events.POINTER_DOWN, (pointer: Phaser.Input.Pointer) =>
      this.walkToClick(pointer.worldX, pointer.worldY),
    );

    this.busy = false;
    this.nearStall = this.currentStall();
    if (deadlinePassed(day)) this.modal = { kind: 'deadline' };
    this.redraw = showScreen(this, () => this.render());
    this.placeKid(0);
  }

  override update(time: number, delta: number): void {
    this.animateSellers(time);
    if (!this.walker || this.busy || this.modal) return;
    const seconds = delta / 1000;
    const { left, right, up, down, a, d, w, s, e } = this.keys;
    const dir = (right.isDown || d.isDown ? 1 : 0) - (left.isDown || a.isDown ? 1 : 0);

    if (dir !== 0 && !this.onStairs()) {
      this.walker.stop();
      this.targetFloor = this.floor;
      const floor = this.layout.floors.find((f) => f.id === this.floor)!;
      const x = Math.min(
        floor.xMax,
        Math.max(floor.xMin, this.walker.position.x + dir * WALK_SPEED * seconds),
      );
      this.walker.position = { x, y: floor.feetY };
      this.walker.facing = dir > 0 ? 1 : -1;
    } else if (this.walker.walking && this.walker.step(seconds)) {
      this.floor = this.targetFloor;
    }

    const wantsUp = Phaser.Input.Keyboard.JustDown(up) || Phaser.Input.Keyboard.JustDown(w);
    const wantsDown = Phaser.Input.Keyboard.JustDown(down) || Phaser.Input.Keyboard.JustDown(s);
    if ((wantsUp || wantsDown) && !this.walker.walking) {
      const end = stairsEndAt(this.layout, { floor: this.floor, x: this.walker.position.x });
      if (end && end.goesUp === wantsUp) {
        this.targetFloor = end.other.floor;
        this.walker.walkTo([toScreen(this.layout, end.here), toScreen(this.layout, end.other)]);
      }
    }
    if (Phaser.Input.Keyboard.JustDown(e)) this.tryEnter();

    this.placeKid(time, dir !== 0 || this.walker.walking);
    const near = this.currentStall();
    if (near !== this.nearStall) {
      this.nearStall = near;
      this.redraw();
    }
  }

  private onStairs(): boolean {
    return this.walker.walking && this.targetFloor !== this.floor;
  }

  private currentStall(): string | undefined {
    if (this.walker.walking) return undefined;
    return stallAt(this.layout, { floor: this.floor, x: this.walker.position.x })?.id;
  }

  /** Sellers breathe; the one the kid stands at waves them in; a banned one keeps arms crossed. */
  private animateSellers(time: number): void {
    const day = state.day;
    if (!day) return;
    this.layout.stalls.forEach((stall, i) => {
      const sprite = this.sellers.get(stall.id);
      if (!sprite) return;
      const sheetKey = `sellers/${stall.sellerId}`;
      const banned = day.stalls.find((s) => s.stallId === stall.id)?.banned ?? false;
      const pose = banned ? 'crossed' : stall.id === this.nearStall ? 'call' : 'idle';
      const frame = animFrame(this.art.sheets[sheetKey]!, pose, time, i * SELLER_OFFSET);
      sprite.setFrame(frameIndex(this.art, sheetKey, frame));
    });
  }

  private placeKid(time: number, moving = false): void {
    const frame = animFrame(this.art.sheets.kid!, moving ? 'walk' : 'idle', time);
    if (footfall(this.kidFrame, frame)) app.sfx.step();
    this.kidFrame = frame;
    this.kid
      .setFrame(frameIndex(this.art, 'kid', frame))
      .setPosition(Math.round(this.walker.position.x), Math.round(this.walker.position.y) + 1)
      .setFlipX(this.walker.facing < 0);
    const origin = feetOrigin(this.art.sheets.kid!, this.walker.facing < 0);
    this.kid.setOrigin(origin.x, origin.y);
  }

  private walkToClick(x: number, y: number): void {
    if (this.busy || this.modal || this.onStairs()) return;
    const target = { floor: floorAtY(this.layout, y), x: Math.round(x) };
    const from = { floor: this.floor, x: this.walker.position.x };
    this.targetFloor = target.floor;
    this.walker.walkTo(planPath(this.layout, from, target));
  }

  private tryEnter(): void {
    const day = state.day;
    const stallId = this.nearStall;
    if (!day || !stallId || this.busy) return;
    const view = day.stalls.find((s) => s.stallId === stallId);
    if (view?.banned) {
      this.showToast(t('error.STALL_BANNED'));
      return;
    }
    const items = enterChoices(day, stallId);
    if (items.length === 0) this.showToast(t('market.nothingHere'));
    else if (items.length === 1) void this.enter(stallId, items[0]!);
    else {
      this.modal = { kind: 'choose', stallId, items };
      this.redraw();
    }
  }

  private async enter(stallId: string, itemId: string): Promise<void> {
    const day = state.day!;
    this.busy = true;
    this.modal = null;
    this.redraw();
    try {
      const session = await app.api.enterStall(day.dayId, stallId, itemId);
      state.session = session;
      this.afterWalk(eventNotes(session.events, day.cashLeft, session.cashLeft), 'CourtScene');
    } catch (error) {
      this.busy = false;
      if (error instanceof ApiError && error.code === 'DEADLINE_PASSED')
        this.modal = { kind: 'deadline' };
      else this.toast = errorText(error);
      this.redraw();
    }
  }

  private async goHome(): Promise<void> {
    const day = state.day!;
    this.busy = true;
    this.redraw();
    try {
      const result = await app.api.goHome(day.dayId);
      state.result = result;
      this.afterWalk(eventNotes(result.events, result.lostToPickpocket, 0), 'ResultScene');
    } catch (error) {
      this.busy = false;
      this.toast = errorText(error);
      this.redraw();
    }
  }

  /** Random events on the walk get a dialog each before the next screen (F4-03). */
  private afterWalk(notes: EventNote[], then: 'CourtScene' | 'ResultScene'): void {
    if (notes.length === 0) {
      goTo(this, then);
      return;
    }
    this.busy = false;
    this.modal = { kind: 'events', notes, then };
    this.redraw();
  }

  private eventModal(notes: EventNote[], then: 'CourtScene' | 'ResultScene'): HTMLElement {
    const note = notes[0]!;
    return el('div', { className: 'modal-backdrop' }, [
      el(
        'div',
        {
          className: `paper settings market-event ${note.event.toLowerCase()}`,
          attrs: { role: 'alertdialog', 'aria-modal': 'true' },
        },
        [
          el('h2', { className: 'title', text: t(note.title) }),
          el('p', { text: t(note.text, { amount: money(note.amount) }) }),
          el('button', {
            className: 'plate',
            text: t('event.continue'),
            onClick: () => {
              const rest = notes.slice(1);
              if (rest.length > 0) {
                this.modal = { kind: 'events', notes: rest, then };
                this.redraw();
              } else {
                this.modal = null;
                goTo(this, then);
              }
            },
          }),
        ],
      ),
    ]);
  }

  private showToast(text: string): void {
    this.toast = text;
    this.redraw();
    this.time.delayedCall(2500, () => {
      if (this.toast === text) {
        this.toast = null;
        this.redraw();
      }
    });
  }

  private render(): HTMLElement[] {
    const day = state.day;
    if (!day) return [];
    const elements: HTMLElement[] = [...marketHud(day)];

    for (const stall of this.layout.stalls) {
      const view = day.stalls.find((s) => s.stallId === stall.id);
      const floor = this.layout.floors.find((f) => f.id === stall.floor)!;
      const left = stall.xMin * BOARD;
      const width = (stall.xMax - stall.xMin) * BOARD;
      elements.push(
        el('span', {
          className: 'stall-sign',
          text: g(`stalls.${stall.id}.sign`),
          style: { left: `${left}px`, top: `${(floor.feetY - 55) * BOARD}px`, width: `${width}px` },
        }),
      );
      if (view?.banned) {
        elements.push(
          el('div', {
            className: 'banned-sign title',
            text: t('market.banned'),
            style: { left: `${left + width / 2}px`, top: `${(floor.feetY - 26) * BOARD}px` },
          }),
        );
      }
      if (stall.id === this.nearStall && view) {
        if (!view.banned) {
          elements.push(
            el('div', {
              className: 'paper callout',
              text: line(view.callout),
              style: { left: bubbleX(left + width / 2), top: `${(floor.feetY - 46) * BOARD}px` },
            }),
          );
        }
        elements.push(
          el(
            'button',
            {
              className: 'plate enter-prompt',
              style: { left: bubbleX(stall.standX * BOARD), top: `${(floor.feetY + 2) * BOARD}px` },
              onClick: () => this.tryEnter(),
            },
            [
              el('b', { text: 'E' }),
              ` ${t('market.enter', { seller: g(`sellers.${stall.sellerId}.name`) })}`,
            ],
          ),
        );
      }
    }

    if (this.listOpen) {
      elements.push(
        el('div', { className: 'paper mom-list market-list' }, [
          el('span', { className: 'title mom-list-title', text: t('home.listTitle') }),
          el(
            'ul',
            {},
            day.shoppingList.map(({ itemId, purchase }) =>
              el('li', {
                className: purchase ? 'bought' : '',
                text: t('home.listItem', {
                  name: g(`items.${itemId}.name`),
                  quantity: g(`items.${itemId}.quantity`),
                }),
              }),
            ),
          ),
        ]),
      );
    }

    elements.push(
      bottomBar(
        tickerParts(day, (s) => g(`stalls.${s.stallId}.sign`)),
        state.player,
        {
          busy: this.busy,
          onList: () => {
            this.listOpen = !this.listOpen;
            this.redraw();
          },
          onGoHome: () => void this.goHome(),
          onSettings: () => {
            this.modal = { kind: 'settings' };
            this.redraw();
          },
        },
      ),
    );
    if (this.toast) elements.push(el('div', { className: 'paper market-toast', text: this.toast }));
    if (this.modal?.kind === 'choose')
      elements.push(this.chooseModal(this.modal.stallId, this.modal.items));
    if (this.modal?.kind === 'deadline') elements.push(this.deadlineModal());
    if (this.modal?.kind === 'events')
      elements.push(this.eventModal(this.modal.notes, this.modal.then));
    if (this.modal?.kind === 'settings') {
      elements.push(
        settingsPanel(() => {
          // Mom's call stays up if the deadline passed while the panel was open.
          this.modal = deadlinePassed(day) ? { kind: 'deadline' } : null;
          this.redraw();
        }),
      );
    }
    return elements;
  }

  private chooseModal(stallId: string, items: string[]): HTMLElement {
    return el('div', { className: 'modal-backdrop' }, [
      el('div', { className: 'paper settings', attrs: { role: 'dialog', 'aria-modal': 'true' } }, [
        el('h2', { className: 'title', text: t('market.choose') }),
        ...items.map((itemId) =>
          el('button', {
            className: 'plate',
            text: t('home.listItem', {
              name: g(`items.${itemId}.name`),
              quantity: g(`items.${itemId}.quantity`),
            }),
            onClick: () => void this.enter(stallId, itemId),
          }),
        ),
        el('button', {
          className: 'wood',
          text: t('market.cancel'),
          onClick: () => {
            this.modal = null;
            this.redraw();
          },
        }),
      ]),
    ]);
  }

  private deadlineModal(): HTMLElement {
    return el('div', { className: 'modal-backdrop' }, [
      el(
        'div',
        { className: 'paper settings', attrs: { role: 'alertdialog', 'aria-modal': 'true' } },
        [
          el('h2', { className: 'title', text: t('market.deadlineTitle') }),
          el('p', { text: t('market.deadlineText') }),
          el('button', {
            className: 'plate',
            text: t('market.goHome'),
            attrs: this.busy ? { disabled: '' } : {},
            onClick: () => void this.goHome(),
          }),
        ],
      ),
    ]);
  }
}
