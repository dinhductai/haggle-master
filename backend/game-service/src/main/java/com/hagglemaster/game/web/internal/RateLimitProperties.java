package com.hagglemaster.game.web.internal;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Per-player limit on actions (docs/07-infrastructure.md: 10 per second).
 *
 * @param actionsPerSecond tokens a player gets back each second, and the most they can save up
 * @param trackedPlayers players remembered at once; the least recently active are forgotten first
 */
@ConfigurationProperties("game.rate-limit")
record RateLimitProperties(Integer actionsPerSecond, Integer trackedPlayers) {

  RateLimitProperties {
    actionsPerSecond = actionsPerSecond == null ? 10 : actionsPerSecond;
    trackedPlayers = trackedPlayers == null ? 10_000 : trackedPlayers;
    if (actionsPerSecond <= 0 || trackedPlayers <= 0) {
      throw new IllegalArgumentException("game.rate-limit values must be positive");
    }
  }
}
