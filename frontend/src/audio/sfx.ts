import type { Settings } from '../state/settings';

type Wave = OscillatorType;

/**
 * Sound effects made in code with Web Audio (no files in M2): the bleep, the gavel, the objection
 * sting and a coin. Volume and mute follow the settings at the moment each sound plays.
 */
export class Sfx {
  private context: AudioContext | null = null;

  constructor(private readonly settings: () => Settings) {}

  private output(): { ctx: AudioContext; gain: GainNode } | null {
    const { volume, muted } = this.settings();
    if (muted || volume === 0 || typeof AudioContext === 'undefined') return null;
    this.context ??= new AudioContext();
    const ctx = this.context;
    if (ctx.state === 'suspended') void ctx.resume();
    const gain = ctx.createGain();
    gain.gain.value = (volume / 100) * 0.4;
    gain.connect(ctx.destination);
    return { ctx, gain };
  }

  private tone(wave: Wave, from: number, to: number, seconds: number, delay = 0): void {
    const out = this.output();
    if (!out) return;
    const { ctx, gain } = out;
    const start = ctx.currentTime + delay;
    const osc = ctx.createOscillator();
    osc.type = wave;
    osc.frequency.setValueAtTime(from, start);
    osc.frequency.exponentialRampToValueAtTime(to, start + seconds);
    gain.gain.setValueAtTime(gain.gain.value, start);
    gain.gain.exponentialRampToValueAtTime(0.001, start + seconds);
    osc.connect(gain);
    osc.start(start);
    osc.stop(start + seconds);
  }

  /** The TV bleep over a swear word. */
  beep(): void {
    this.tone('square', 1000, 1000, 0.35);
  }

  /** Two wooden knocks. */
  gavel(): void {
    this.tone('triangle', 180, 60, 0.12);
    this.tone('triangle', 180, 60, 0.12, 0.18);
  }

  objection(): void {
    this.tone('sawtooth', 220, 660, 0.25);
  }

  coin(): void {
    this.tone('square', 988, 988, 0.08);
    this.tone('square', 1319, 1319, 0.25, 0.08);
  }

  /** A falling "wah" for the laughing cats when no meme sound is set. */
  laugh(): void {
    for (let i = 0; i < 3; i += 1) this.tone('sawtooth', 520, 300, 0.14, i * 0.17);
  }
}
