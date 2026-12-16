package com.hagglemaster.game.market.internal;

import com.hagglemaster.game.content.GameContent;
import com.hagglemaster.game.content.MarketLayout.FloorPoint;
import com.hagglemaster.game.market.DaySnapshot;
import com.hagglemaster.game.market.MarketActions;
import com.hagglemaster.game.market.MarketEvent;
import com.hagglemaster.game.market.domain.RandomEvents;
import com.hagglemaster.game.market.domain.Walking;
import com.hagglemaster.game.shared.ErrorCode;
import com.hagglemaster.game.shared.GameClock;
import com.hagglemaster.game.shared.GameException;
import com.hagglemaster.game.shared.Money;
import com.hagglemaster.game.shared.PlayerId;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Runs inside the courtroom's transaction (MANDATORY: never on its own). */
@Service
@Transactional(propagation = Propagation.MANDATORY)
class MarketActionService implements MarketActions {

  /** Entering a stall costs one minute on top of walking (docs/03-domain-rules.md). */
  static final int ENTER_MINUTES = 1;

  private final DayRepository days;
  private final DayStallRepository stalls;
  private final StallOfferRepository offers;
  private final DayStore store;
  private final GameContent content;
  private final Walking walking;

  MarketActionService(
      DayRepository days,
      DayStallRepository stalls,
      StallOfferRepository offers,
      DayStore store,
      GameContent content) {
    this.days = days;
    this.stalls = stalls;
    this.offers = offers;
    this.store = store;
    this.content = content;
    this.walking = new Walking(content.layout());
  }

  @Override
  public DaySnapshot day(PlayerId playerId, UUID dayId) {
    return store.snapshot(ownDay(playerId, dayId));
  }

  @Override
  public Arrival walkTo(UUID dayId, String stallId) {
    DayEntity day = load(dayId);
    FloorPoint from = point(day.position());
    FloorPoint target = Walking.standingPoint(content.stall(stallId).orElseThrow());
    List<MarketEvent> events =
        store.applyRandomEvents(
            day,
            new RandomEvents.Walk(
                stallId,
                GameClock.ofMinutes(day.clock()),
                true,
                Walking.changesFloor(from, target)));
    day.advanceClock(walking.minutes(from, target) + ENTER_MINUTES);
    day.moveTo(stallId);
    return new Arrival(store.snapshot(day), events);
  }

  @Override
  public DaySnapshot spendMinutes(UUID dayId, int minutes) {
    DayEntity day = load(dayId);
    day.advanceClock(minutes);
    return store.snapshot(day);
  }

  @Override
  public void recordPurchase(UUID dayId, String stallId, String itemId, Money price) {
    load(dayId).recordPurchase(itemId, stallId, price.vnd());
  }

  @Override
  public void banStall(UUID dayId, String stallId, String itemId) {
    stalls.findById(new DayStallEntity.Key(dayId, stallId)).orElseThrow().ban();
    BigDecimal markup = BigDecimal.valueOf(content.globals().reputationMarkup());
    offers.findByKeyDayIdAndKeyItemId(dayId, itemId).stream()
        .filter(offer -> !offer.stallId().equals(stallId))
        .forEach(offer -> offer.applyReputationMarkup(markup));
  }

  private DayEntity ownDay(PlayerId playerId, UUID dayId) {
    return days.findById(dayId)
        .filter(day -> day.playerId().equals(playerId.value()))
        .orElseThrow(() -> new GameException(ErrorCode.DAY_NOT_FOUND, "No such day " + dayId));
  }

  private DayEntity load(UUID dayId) {
    return days.findById(dayId).orElseThrow();
  }

  private FloorPoint point(String position) {
    if (DaySnapshot.ENTRANCE.equals(position)) {
      return walking.entrance();
    }
    return Walking.standingPoint(content.stall(position).orElseThrow());
  }
}
