package com.hagglemaster.game.shared;

/**
 * An amount of Vietnamese dong. Always non-negative and a multiple of 1,000, since the market never
 * deals in smaller notes (docs/03-domain-rules.md). Prices computed from factors pass through
 * {@link #round1000} or {@link #roundUp1000} before becoming {@code Money}.
 */
public record Money(long vnd) implements Comparable<Money> {

  public static final long STEP = 1_000;
  public static final Money ZERO = new Money(0);

  /**
   * Absorbs floating-point noise before rounding, e.g. {@code 125000 * 1.12 = 140000.00000000003}
   * must round up to 140,000, not 141,000. Far below any real price difference.
   */
  private static final double EPSILON_STEPS = 1e-9;

  public Money {
    if (vnd < 0) {
      throw new IllegalArgumentException("Money cannot be negative: " + vnd);
    }
    if (vnd % STEP != 0) {
      throw new IllegalArgumentException("Money must be a multiple of 1000: " + vnd);
    }
  }

  public static Money of(long vnd) {
    return new Money(vnd);
  }

  /** Rounds to the nearest 1,000; exactly half rounds up ({@code round1000} in the docs). */
  public static Money round1000(double vnd) {
    return of(roundToStep(vnd, STEP, false));
  }

  /** Rounds up to the next 1,000 ({@code roundUp1000} in the docs). */
  public static Money roundUp1000(double vnd) {
    return roundUp(vnd, STEP);
  }

  /** Rounds up to the next multiple of {@code step}, e.g. 10,000 for mom's budget. */
  public static Money roundUp(double vnd, long step) {
    if (step <= 0 || step % STEP != 0) {
      throw new IllegalArgumentException("step must be a positive multiple of 1000: " + step);
    }
    return of(roundToStep(vnd, step, true));
  }

  public Money plus(Money other) {
    return of(vnd + other.vnd);
  }

  /** Throws if the result would be negative; callers check affordability first. */
  public Money minus(Money other) {
    return of(vnd - other.vnd);
  }

  public static Money max(Money a, Money b) {
    return a.compareTo(b) >= 0 ? a : b;
  }

  public boolean isLessThan(Money other) {
    return vnd < other.vnd;
  }

  public boolean isGreaterThan(Money other) {
    return vnd > other.vnd;
  }

  @Override
  public int compareTo(Money other) {
    return Long.compare(vnd, other.vnd);
  }

  private static long roundToStep(double vnd, long step, boolean up) {
    if (Double.isNaN(vnd) || Double.isInfinite(vnd) || vnd < 0) {
      throw new IllegalArgumentException("Cannot round to money: " + vnd);
    }
    double steps = vnd / step;
    double rounded =
        up ? Math.ceil(steps - EPSILON_STEPS) : Math.floor(steps + 0.5 + EPSILON_STEPS);
    return (long) rounded * step;
  }
}
