package com.hagglemaster.game.web.internal;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.bucket4j.TimeMeter;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class RateLimiterTest {

  /** Time stands still unless a test moves it. */
  static final class ManualTime implements TimeMeter {
    private final AtomicLong nanos = new AtomicLong();

    @Override
    public long currentTimeNanos() {
      return nanos.get();
    }

    @Override
    public boolean isWallClockBased() {
      return false;
    }

    void advanceMillis(long millis) {
      nanos.addAndGet(TimeUnit.MILLISECONDS.toNanos(millis));
    }
  }

  private final ManualTime time = new ManualTime();
  private final RateLimiter limiter = new RateLimiter(new RateLimitProperties(10, 3), time);

  @Test
  void tenActionsPassAndTheEleventhWaits() {
    assertThat(IntStream.range(0, 10).allMatch(i -> limiter.tryAcquire("alice"))).isTrue();

    assertThat(limiter.tryAcquire("alice")).isFalse();
  }

  @Test
  void oneActionComesBackEveryTenthOfASecond() {
    IntStream.range(0, 10).forEach(i -> limiter.tryAcquire("alice"));

    time.advanceMillis(100);

    assertThat(limiter.tryAcquire("alice")).isTrue();
    assertThat(limiter.tryAcquire("alice")).isFalse();
  }

  @Test
  void playersHaveTheirOwnAllowance() {
    IntStream.range(0, 10).forEach(i -> limiter.tryAcquire("alice"));

    assertThat(limiter.tryAcquire("bob")).isTrue();
  }

  @Test
  void theLeastRecentlyActivePlayerIsForgottenBeyondTheTrackedCount() {
    IntStream.range(0, 10).forEach(i -> limiter.tryAcquire("alice"));
    limiter.tryAcquire("bob");
    limiter.tryAcquire("carol");
    limiter.tryAcquire("dave"); // four players, three tracked: alice goes

    assertThat(limiter.tryAcquire("alice")).isTrue();
  }

  @Test
  void defaultsAreTenPerSecond() {
    RateLimitProperties defaults = new RateLimitProperties(null, null);

    assertThat(defaults.actionsPerSecond()).isEqualTo(10);
    assertThat(defaults.trackedPlayers()).isEqualTo(10_000);
  }
}
