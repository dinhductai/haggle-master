package com.hagglemaster.game.market;

import com.hagglemaster.game.shared.PlayerId;
import java.util.Optional;

/** Public API of the market module for days. */
public interface MarketDays {

  /**
   * Starts a day, or returns the day already in progress. Safe when two requests arrive at once:
   * both get the same day.
   */
  Started start(PlayerId playerId);

  Optional<DaySnapshot> current(PlayerId playerId);

  /**
   * @param created false when the player already had a day in progress
   */
  record Started(DaySnapshot day, boolean created) {}
}
