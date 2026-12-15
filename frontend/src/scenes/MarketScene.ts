import Phaser from 'phaser';
import { state } from '../state/store';
import { drawMarket } from './marketArt';

/** The market. Walking, stalls and the HUD arrive in F2-03; for now it shows the market. */
export class MarketScene extends Phaser.Scene {
  constructor() {
    super('MarketScene');
  }

  create(): void {
    const { art, layout } = state;
    if (!art || !layout) throw new Error('MarketScene needs the art and the layout from BootScene');
    drawMarket(this, art, layout);
  }
}
