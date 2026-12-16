package com.hagglemaster.game.market;

import com.hagglemaster.game.shared.PlayerId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Public API of the market module for days. */
public interface MarketDays {

  /**
   * Starts a day, or returns the day already in progress. Safe when two requests arrive at once:
   * both get the same day.
   */
  Started start(PlayerId playerId);

  Optional<DaySnapshot> current(PlayerId playerId);

  /**
   * Ends the player's day: no more shopping. Joins the caller's transaction. Calling it again on a
   * finished day changes nothing. Another player's day is {@code DAY_NOT_FOUND}.
   */
  Departure finish(PlayerId playerId, UUID dayId);

  /**
   * @param day the day, now {@code FINISHED}
   * @param minutesToEntrance walk from where the player stands to the market entrance
   * @param wasShopping false when the day had already been finished before this call
   */
  /**
   * @param events what happened on the way out (only on the first call; empty when the day was
   *     already finished)
   */
  record Departure(
      DaySnapshot day, int minutesToEntrance, boolean wasShopping, List<MarketEvent> events) {

    public Departure {
      events = List.copyOf(events);
    }
  }

  /**
   * @param created false when the player already had a day in progress
   */
  record Started(DaySnapshot day, boolean created) {}
}
