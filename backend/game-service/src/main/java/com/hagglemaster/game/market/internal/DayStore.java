package com.hagglemaster.game.market.internal;

import com.hagglemaster.game.content.GameContent;
import com.hagglemaster.game.content.MarketLayout;
import com.hagglemaster.game.content.MarketLayout.FloorPoint;
import com.hagglemaster.game.market.DaySnapshot;
import com.hagglemaster.game.market.MarketDays;
import com.hagglemaster.game.market.MarketEvent;
import com.hagglemaster.game.market.domain.GeneratedDay;
import com.hagglemaster.game.market.domain.RandomEvents;
import com.hagglemaster.game.market.domain.Walking;
import com.hagglemaster.game.shared.ErrorCode;
import com.hagglemaster.game.shared.GameClock;
import com.hagglemaster.game.shared.GameException;
import com.hagglemaster.game.shared.Money;
import com.hagglemaster.game.shared.PlayerId;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Transactional reads and writes of days; {@link DayService} adds the retry around creation. */
@Component
class DayStore {

  private final DayRepository days;
  private final DayStallRepository stalls;
  private final StallOfferRepository offers;
  private final GameContent content;
  private final Clock clock;

  DayStore(
      DayRepository days,
      DayStallRepository stalls,
      StallOfferRepository offers,
      GameContent content,
      Clock clock) {
    this.days = days;
    this.stalls = stalls;
    this.offers = offers;
    this.content = content;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  Optional<DaySnapshot> current(PlayerId playerId) {
    return days.findByPlayerIdAndStatus(playerId.value(), DayEntity.Status.SHOPPING)
        .map(this::snapshot);
  }

  @Transactional
  MarketDays.Departure finish(PlayerId playerId, UUID dayId) {
    DayEntity day =
        days.findById(dayId)
            .filter(d -> d.playerId().equals(playerId.value()))
            .orElseThrow(() -> new GameException(ErrorCode.DAY_NOT_FOUND, "No such day " + dayId));
    boolean wasShopping = day.status() == DayEntity.Status.SHOPPING;
    Walking walking = new Walking(content.layout());
    FloorPoint from =
        DaySnapshot.ENTRANCE.equals(day.position())
            ? walking.entrance()
            : Walking.standingPoint(content.stall(day.position()).orElseThrow());
    List<MarketEvent> events = List.of();
    if (wasShopping) {
      events =
          applyRandomEvents(
              day,
              new RandomEvents.Walk(
                  DaySnapshot.ENTRANCE,
                  GameClock.ofMinutes(day.clock()),
                  false,
                  Walking.changesFloor(from, walking.entrance())));
      day.finish();
      days.saveAndFlush(day);
    }
    return new MarketDays.Departure(
        snapshot(day), walking.minutes(from, walking.entrance()), wasShopping, events);
  }

  /**
   * Rolls the walk's events and applies them to the day: gossip costs minutes, a pickpocket cash.
   */
  List<MarketEvent> applyRandomEvents(DayEntity day, RandomEvents.Walk walk) {
    RandomEvents.Outcome outcome =
        new RandomEvents(content.globals().randomEvents())
            .roll(
                day.seed(),
                walk,
                new RandomEvents.Today(day.gossiped(), day.pickpocketLoss() > 0),
                Money.of(day.budget() - day.cashSpent() - day.pickpocketLoss()));
    List<MarketEvent> events = new ArrayList<>();
    if (outcome.gossip()) {
      day.recordGossip();
      day.advanceClock(outcome.extraMinutes());
      events.add(MarketEvent.GOSSIP);
    }
    if (outcome.pickpocket()) {
      day.recordPickpocket(outcome.stolen().vnd());
      events.add(MarketEvent.PICKPOCKET);
    }
    return events;
  }

  /** Flushes, so a concurrent day for the same player fails here on the unique index. */
  @Transactional
  DaySnapshot create(PlayerId playerId, GeneratedDay generated) {
    UUID dayId = UUID.randomUUID();
    DayEntity day =
        new DayEntity(
            dayId,
            playerId.value(),
            days.countByPlayerId(playerId.value()) + 1,
            generated.seed(),
            generated.timeslot(),
            generated.weather(),
            generated.schedule().start().minutes(),
            generated.schedule().deadline().minutes(),
            generated.budget().vnd(),
            DaySnapshot.ENTRANCE,
            generated.shoppingList(),
            clock.instant());
    days.saveAndFlush(day);
    for (GeneratedDay.DayStall stall : generated.stalls()) {
      stalls.save(
          new DayStallEntity(
              dayId,
              stall.stallId(),
              stall.sellerId(),
              stall.personality(),
              stall.location(),
              stall.flags()));
      stall
          .offers()
          .forEach(
              (itemId, offer) ->
                  offers.save(
                      new StallOfferEntity(
                          dayId,
                          stall.stallId(),
                          itemId,
                          offer.marketPrice().vnd(),
                          offer.initialAsk().vnd(),
                          offer.threshold().vnd(),
                          offer.cost().vnd())));
    }
    stalls.flush();
    offers.flush();
    return snapshot(day);
  }

  DaySnapshot snapshot(DayEntity day) {
    Map<String, List<StallOfferEntity>> offersByStall =
        offers.findByKeyDayId(day.id()).stream()
            .collect(Collectors.groupingBy(StallOfferEntity::stallId));
    Map<String, DayStallEntity> stallsById =
        stalls.findByKeyDayId(day.id()).stream()
            .collect(Collectors.toMap(DayStallEntity::stallId, Function.identity()));
    List<DaySnapshot.Stall> stallViews =
        content.layout().stalls().stream()
            .map(MarketLayout.Stall::id)
            .filter(stallsById::containsKey)
            .map(id -> stall(stallsById.get(id), offersByStall.getOrDefault(id, List.of())))
            .toList();
    List<DaySnapshot.ShoppingEntry> list =
        day.shoppingItems().stream()
            .sorted(Comparator.comparing(item -> groupOrder(item.itemId())))
            .map(
                item ->
                    new DaySnapshot.ShoppingEntry(
                        item.itemId(),
                        item.purchasedStallId(),
                        item.pricePaid() == null ? null : Money.of(item.pricePaid())))
            .toList();
    return new DaySnapshot(
        day.id(),
        PlayerId.of(day.playerId()),
        day.number(),
        day.seed(),
        DaySnapshot.Status.valueOf(day.status().name()),
        day.timeslot(),
        day.weather(),
        GameClock.ofMinutes(day.clock()),
        GameClock.ofMinutes(day.deadline()),
        Money.of(day.budget()),
        Money.of(day.cashSpent()),
        Money.of(day.pickpocketLoss()),
        day.gossiped(),
        day.position(),
        list,
        stallViews);
  }

  private DaySnapshot.Stall stall(DayStallEntity stall, List<StallOfferEntity> stallOffers) {
    MarketLayout.Stall layout = content.stall(stall.stallId()).orElseThrow();
    List<DaySnapshot.Offer> ordered =
        layout.items().stream()
            .flatMap(itemId -> stallOffers.stream().filter(o -> o.itemId().equals(itemId)).limit(1))
            .map(
                o ->
                    new DaySnapshot.Offer(
                        o.itemId(),
                        Money.of(o.marketPrice()),
                        Money.of(o.initialAsk()),
                        Money.of(o.threshold()),
                        Money.of(o.cost()),
                        o.reputationMarkup()))
            .toList();
    return new DaySnapshot.Stall(
        stall.stallId(),
        stall.sellerId(),
        stall.personality(),
        stall.location(),
        stall.flags(),
        stall.banned(),
        ordered);
  }

  /** MEAT, FISH, VEG: the order mom reads the list in. */
  private int groupOrder(String itemId) {
    return content.item(itemId).map(item -> item.group().ordinal()).orElse(Integer.MAX_VALUE);
  }
}
