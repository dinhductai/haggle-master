package com.hagglemaster.game.market;

import com.hagglemaster.game.content.Personality;
import com.hagglemaster.game.content.StallFlag;
import com.hagglemaster.game.content.StallLocation;
import com.hagglemaster.game.content.Timeslot;
import com.hagglemaster.game.content.Weather;
import com.hagglemaster.game.market.domain.Deadline;
import com.hagglemaster.game.shared.ErrorCode;
import com.hagglemaster.game.shared.GameClock;
import com.hagglemaster.game.shared.GameException;
import com.hagglemaster.game.shared.Money;
import com.hagglemaster.game.shared.PlayerId;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A day as stored, including the server-only threshold and cost. Web layers must map it to a view
 * that leaves those out.
 */
public record DaySnapshot(
    UUID dayId,
    PlayerId playerId,
    int number,
    long seed,
    Status status,
    Timeslot timeslot,
    Weather weather,
    GameClock clock,
    GameClock deadline,
    Money budget,
    Money cashSpent,
    Money pickpocketLoss,
    boolean gossiped,
    String position,
    List<ShoppingEntry> shoppingList,
    List<Stall> stalls) {

  public static final String ENTRANCE = "entrance";

  public enum Status {
    SHOPPING,
    FINISHED
  }

  public DaySnapshot {
    shoppingList = List.copyOf(shoppingList);
    stalls = List.copyOf(stalls);
  }

  public Money cashLeft() {
    return budget.minus(cashSpent).minus(pickpocketLoss);
  }

  /**
   * Market actions need a day still in progress and before mom's deadline: a finished day is {@code
   * DAY_NOT_FOUND}, the deadline minute and after {@code DEADLINE_PASSED}.
   */
  public void requireShopping() {
    if (status != Status.SHOPPING) {
      throw new GameException(ErrorCode.DAY_NOT_FOUND, "Day " + dayId + " is finished");
    }
    Deadline.requireBefore(clock, deadline);
  }

  /** {@code purchasedStallId} and {@code pricePaid} are null until bought. */
  public record ShoppingEntry(String itemId, String purchasedStallId, Money pricePaid) {}

  public record Stall(
      String stallId,
      String sellerId,
      Personality personality,
      StallLocation location,
      Set<StallFlag> flags,
      boolean banned,
      List<Offer> offers) {

    public Stall {
      flags = Set.copyOf(flags);
      offers = List.copyOf(offers);
    }
  }

  public record Offer(
      String itemId,
      Money marketPrice,
      Money initialAsk,
      Money threshold,
      Money cost,
      BigDecimal reputationMarkup) {

    /** The public asking price, including the bad-reputation markup. */
    public Money askPrice() {
      return Money.roundUp1000(initialAsk.vnd() * reputationMarkup.doubleValue());
    }
  }
}
