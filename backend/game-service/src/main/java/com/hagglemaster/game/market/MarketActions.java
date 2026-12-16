package com.hagglemaster.game.market;

import com.hagglemaster.game.shared.Money;
import com.hagglemaster.game.shared.PlayerId;
import java.util.List;
import java.util.UUID;

/**
 * Changes the courtroom makes to a day, called inside the courtroom's transaction so a response
 * always shows the day already updated. The courtroom calls the market, never the reverse.
 */
public interface MarketActions {

  /** The player's own day; anyone else's is {@code DAY_NOT_FOUND}. */
  DaySnapshot day(PlayerId playerId, UUID dayId);

  /**
   * Walk from the current position to the stall: travel minutes plus one, as documented, plus any
   * random event on the way.
   */
  Arrival walkTo(UUID dayId, String stallId);

  DaySnapshot spendMinutes(UUID dayId, int minutes);

  /** Cross the item off mom's list and pay for it. */
  void recordPurchase(UUID dayId, String stallId, String itemId, Money price);

  /**
   * Ban the stall for the rest of the day; other stalls selling the same item raise their ask by
   * the reputation markup for sessions opened from now on.
   */
  void banStall(UUID dayId, String stallId, String itemId);

  /**
   * @param day the day after the walk
   * @param events what happened on the way, in the order it happened
   */
  record Arrival(DaySnapshot day, List<MarketEvent> events) {

    public Arrival {
      events = List.copyOf(events);
    }
  }
}
