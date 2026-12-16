import type { Settings } from '../state/settings';
import { ambienceGain, JINGLES, soundRandom, type Jingle } from './music';

type Wave = OscillatorType;

/**
 * Sound made in code with Web Audio (no sound files): effects, short tunes and the market's
 * background murmur. Effects read volume and mute as they play; the murmur follows `refresh()`.
 */
export class Sfx {
  private context: AudioContext | null = null;
  private noise: AudioBuffer | null = null;
  private readonly random = soundRandom(20261216);
  private bed: { gain: GainNode; sources: AudioScheduledSourceNode[]; timer: number } | null = null;

  constructor(private readonly settings: () => Settings) {}

  private audio(): AudioContext | null {
    if (typeof AudioContext === 'undefined') return null;
    this.context ??= new AudioContext();
    if (this.context.state === 'suspended') void this.context.resume();
    return this.context;
  }

  /** Two seconds of white noise, made once and looped or cut short as needed. */
  private noiseBuffer(ctx: AudioContext): AudioBuffer {
    if (!this.noise) {
      this.noise = ctx.createBuffer(1, ctx.sampleRate * 2, ctx.sampleRate);
      const data = this.noise.getChannelData(0);
      for (let i = 0; i < data.length; i += 1) data[i] = this.random() * 2 - 1;
    }
    return this.noise;
  }

  private output(): { ctx: AudioContext; gain: GainNode } | null {
    const { volume, muted } = this.settings();
    if (muted || volume === 0) return null;
    const ctx = this.audio();
    if (!ctx) return null;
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

  /** A soft scuff of a sandal on wet concrete. */
  step(): void {
    const out = this.output();
    if (!out) return;
    const { ctx, gain } = out;
    const source = ctx.createBufferSource();
    source.buffer = this.noiseBuffer(ctx);
    const filter = ctx.createBiquadFilter();
    filter.type = 'lowpass';
    filter.frequency.value = 700;
    gain.gain.setValueAtTime(gain.gain.value * 0.5, ctx.currentTime);
    gain.gain.exponentialRampToValueAtTime(0.001, ctx.currentTime + 0.06);
    source.connect(filter).connect(gain);
    source.start(ctx.currentTime, this.random(), 0.06);
  }

  /** Mom's sharp "What?!" then a scolding fall, wobbling like a raised voice. */
  momShout(): void {
    this.tone('sawtooth', 330, 440, 0.18);
    this.tone('sawtooth', 440, 196, 0.45, 0.22);
    this.tone('square', 445, 200, 0.45, 0.22);
  }

  jingle(kind: Jingle, delay = 0): void {
    const wave: Wave = kind === 'win' ? 'square' : 'triangle';
    for (const note of JINGLES[kind])
      this.tone(wave, note.hz, note.hz, note.seconds, delay + note.at);
  }

  /**
   * The market's murmur: noise shaped into a crowd, with a seller calling out now and then, and a
   * hiss of rain on rainy days. Runs until `stopAmbience()`.
   */
  startAmbience(rain: boolean): void {
    this.stopAmbience();
    const ctx = this.audio();
    if (!ctx) return;
    const gain = ctx.createGain();
    gain.gain.value = ambienceGain(this.settings());
    gain.connect(ctx.destination);
    const loop = (type: BiquadFilterType, hz: number, level: number) => {
      const source = ctx.createBufferSource();
      source.buffer = this.noiseBuffer(ctx);
      source.loop = true;
      const filter = ctx.createBiquadFilter();
      filter.type = type;
      filter.frequency.value = hz;
      filter.Q.value = 0.7;
      const part = ctx.createGain();
      part.gain.value = level;
      source.connect(filter).connect(part).connect(gain);
      source.start();
      return { source, part };
    };
    const crowd = loop('bandpass', 450, 1);
    // The crowd swells and settles every few seconds: its own level moves between 0.7 and 1.3.
    const swell = ctx.createOscillator();
    swell.frequency.value = 0.2;
    const depth = ctx.createGain();
    depth.gain.value = 0.3;
    swell.connect(depth).connect(crowd.part.gain);
    swell.start();
    const sources: AudioScheduledSourceNode[] = [crowd.source, swell];
    if (rain) sources.push(loop('highpass', 3000, 0.8).source);
    const callOut = (): void => {
      if (!this.bed) return;
      const start = ctx.currentTime;
      const osc = ctx.createOscillator();
      osc.type = 'triangle';
      const hz = 500 + this.random() * 250;
      osc.frequency.setValueAtTime(hz, start);
      osc.frequency.linearRampToValueAtTime(hz * 1.25, start + 0.25);
      osc.frequency.linearRampToValueAtTime(hz * 0.9, start + 0.6);
      const voice = ctx.createGain();
      voice.gain.setValueAtTime(0.6, start);
      voice.gain.exponentialRampToValueAtTime(0.001, start + 0.6);
      osc.connect(voice).connect(gain);
      osc.start(start);
      osc.stop(start + 0.6);
      this.bed.timer = window.setTimeout(callOut, 3000 + this.random() * 5000);
    };
    this.bed = { gain, sources, timer: window.setTimeout(callOut, 2000) };
  }

  stopAmbience(): void {
    if (!this.bed) return;
    window.clearTimeout(this.bed.timer);
    for (const source of this.bed.sources) source.stop();
    this.bed.gain.disconnect();
    this.bed = null;
  }

  /** Puts a new volume or mute into effect on the murmur that is already playing. */
  refresh(): void {
    if (!this.bed || !this.context) return;
    this.bed.gain.gain.setTargetAtTime(
      ambienceGain(this.settings()),
      this.context.currentTime,
      0.1,
    );
  }
}
