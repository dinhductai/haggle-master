package com.hagglemaster.game.shared;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.SplittableRandom;

/**
 * The only source of randomness in game logic. Each day has one seed; every decision draws from a
 * stream split off by purpose ({@code seed ^ hash(purpose)}, docs/03-domain-rules.md), so the
 * weather does not change when a stall is visited in a different order, and the same seed replays
 * the same day.
 */
public final class SeededRandom {

  private static final long FNV_OFFSET = 0xcbf29ce484222325L;
  private static final long FNV_PRIME = 0x100000001b3L;

  private final SplittableRandom random;

  private SeededRandom(long seed) {
    this.random = new SplittableRandom(seed);
  }

  /** A stream for one purpose, e.g. {@code "weather"} or {@code "stall:ba-tu-beef"}. */
  public static SeededRandom forPurpose(long daySeed, String purpose) {
    return new SeededRandom(daySeed ^ hash(purpose));
  }

  /** Uniform in {@code [min, max)}. */
  public double uniform(double min, double max) {
    if (!(min < max)) {
      throw new IllegalArgumentException("min must be < max: " + min + ", " + max);
    }
    return random.nextDouble(min, max);
  }

  /** True with the given probability in {@code [0, 1]}. */
  public boolean chance(double probability) {
    if (probability < 0 || probability > 1) {
      throw new IllegalArgumentException("probability in [0, 1]: " + probability);
    }
    return random.nextDouble() < probability;
  }

  /** Uniform in {@code [0, bound)}. */
  public int nextInt(int bound) {
    return random.nextInt(bound);
  }

  public <T> T pick(List<T> values) {
    if (values.isEmpty()) {
      throw new IllegalArgumentException("Cannot pick from an empty list");
    }
    return values.get(random.nextInt(values.size()));
  }

  /**
   * 64-bit FNV-1a over UTF-8: fixed by this code rather than {@link String#hashCode()}, and 64 bits
   * wide so purposes rarely collide. Changing it changes every saved day's replay.
   */
  static long hash(String purpose) {
    long hash = FNV_OFFSET;
    for (byte b : purpose.getBytes(StandardCharsets.UTF_8)) {
      hash ^= b & 0xff;
      hash *= FNV_PRIME;
    }
    return hash;
  }
}
