package com.hagglemaster.game.web.internal;

import io.github.bucket4j.Bucket;
import io.github.bucket4j.TimeMeter;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One token bucket per player, in memory: the game service runs as a single instance
 * (docs/05-data-model.md). Move to Redis if that changes.
 */
class RateLimiter {

  private final int perSecond;
  private final TimeMeter time;
  private final Map<String, Bucket> buckets;

  RateLimiter(RateLimitProperties properties, TimeMeter time) {
    this.perSecond = properties.actionsPerSecond();
    this.time = time;
    int tracked = properties.trackedPlayers();
    this.buckets =
        new LinkedHashMap<>(16, 0.75f, true) {
          @Override
          protected boolean removeEldestEntry(Map.Entry<String, Bucket> eldest) {
            return size() > tracked;
          }
        };
  }

  /** Takes one action from the player's allowance; false when it is used up. */
  boolean tryAcquire(String player) {
    Bucket bucket;
    synchronized (buckets) {
      bucket = buckets.computeIfAbsent(player, key -> newBucket());
    }
    return bucket.tryConsume(1);
  }

  private Bucket newBucket() {
    return Bucket.builder()
        .addLimit(limit -> limit.capacity(perSecond).refillGreedy(perSecond, Duration.ofSeconds(1)))
        .withCustomTimePrecision(time)
        .build();
  }
}
