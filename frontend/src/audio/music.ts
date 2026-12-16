import type { Settings } from '../state/settings';

/** One note of a short tune: when it starts, how long it lasts (seconds) and its pitch (Hz). */
export interface Note {
  at: number;
  seconds: number;
  hz: number;
}

/** Pitch of a note `semitones` above (or below) A4 = 440 Hz. */
export function pitch(semitones: number): number {
  return 440 * 2 ** (semitones / 12);
}

const C5 = 3;
const notes = (steps: readonly (readonly [semitones: number, seconds: number])[]): Note[] => {
  let at = 0;
  return steps.map(([semitones, seconds]) => {
    const note = { at, seconds, hz: pitch(semitones) };
    at += seconds;
    return note;
  });
};

/** Short tunes for coming home (F4-06): a rising arpeggio when praised, a sagging one when not. */
export const JINGLES = {
  win: notes([
    [C5, 0.1],
    [C5 + 4, 0.1],
    [C5 + 7, 0.1],
    [C5 + 12, 0.35],
  ]),
  lose: notes([
    [C5 + 7, 0.25],
    [C5 + 6, 0.25],
    [C5 + 5, 0.25],
    [C5 + 4, 0.7],
  ]),
} as const;

export type Jingle = keyof typeof JINGLES;

/** The market's background murmur sits well under the effects: a tenth of their loudness. */
export function ambienceGain(settings: Settings): number {
  return settings.muted ? 0 : (settings.volume / 100) * 0.04;
}

/**
 * Numbers in [0, 1) for the texture of sound only (noise, when a seller calls out). Game randomness
 * stays on the server (ADR-08); this is a small seeded generator (mulberry32) so it never needs
 * Math.random.
 */
export function soundRandom(seed: number): () => number {
  let state = seed >>> 0;
  return () => {
    state = (state + 0x6d2b79f5) >>> 0;
    let t = state;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

/** Footsteps sound when a foot lands: on the two contact frames of the walk cycle. */
export function footfall(previous: string, frame: string): boolean {
  return frame !== previous && (frame === 'walk0' || frame === 'walk2');
}
