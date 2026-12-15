import type { CourtActionResult, Outcome } from '../api/types';

/** What the courtroom shows after an action (docs/06-frontend.md, CourtScene). */
export interface CourtEffects {
  /** Dim the room and pop up the laughing meme. */
  meme: boolean;
  catsLaugh: boolean;
  /** The judge bangs the gavel and says judgeLine. */
  judgeSlam: boolean;
  heartLost: boolean;
  /** Big "OBJECTION!" and a screen shake. */
  objection: boolean;
  /** The bought stamp, then back to the market. */
  sold: boolean;
  /** The court closes the session: the banned dialog. */
  banned: boolean;
  /** Seller pose: laughing at you, crossed arms when beaten, idle otherwise. */
  sellerPose: 'idle' | 'laugh' | 'crossed' | 'point';
}

const RIDICULED: ReadonlySet<Outcome> = new Set(['OFFER_ABSURD', 'COMPLAINT_INVALID']);
const SOLD: ReadonlySet<Outcome> = new Set(['OFFER_ACCEPTED', 'ACCEPTED_ASK']);

export function effectsFor(result: CourtActionResult): CourtEffects {
  const ridiculed = RIDICULED.has(result.outcome);
  const banned = result.session.status === 'BANNED';
  return {
    meme: ridiculed,
    catsLaugh: result.reaction.catsLaugh,
    judgeSlam: ridiculed && result.reaction.judgeLine !== null,
    heartLost: result.reaction.heartLost,
    objection: result.outcome === 'COMPLAINT_VALID',
    sold: SOLD.has(result.outcome),
    banned,
    sellerPose: banned
      ? 'point'
      : ridiculed
        ? 'laugh'
        : result.outcome === 'COMPLAINT_VALID'
          ? 'crossed'
          : 'idle',
  };
}
