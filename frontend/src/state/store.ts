import type { CourtSessionView, DayResultView, DayView, PlayerView } from '../api/types';
import type { ArtManifest } from '../art/art';
import type { MarketLayout } from './layout';

/**
 * The client's copy of what the server last said. Scenes read it and replace parts with each
 * response; nothing here is computed on the client (docs/06-frontend.md section 3).
 */
export interface GameState {
  player: PlayerView | null;
  layout: MarketLayout | null;
  art: ArtManifest | null;
  day: DayView | null;
  session: CourtSessionView | null;
  result: DayResultView | null;
}

export const state: GameState = {
  player: null,
  layout: null,
  art: null,
  day: null,
  session: null,
  result: null,
};
