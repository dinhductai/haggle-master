package com.hagglemaster.game.home.internal;

import com.hagglemaster.game.content.GameContent;
import com.hagglemaster.game.home.DayResult;
import com.hagglemaster.game.home.Home;
import com.hagglemaster.game.home.domain.HomeJudge;
import com.hagglemaster.game.home.domain.Verdict;
import com.hagglemaster.game.market.DaySnapshot;
import com.hagglemaster.game.market.MarketDays;
import com.hagglemaster.game.player.Players;
import com.hagglemaster.game.shared.GameClock;
import com.hagglemaster.game.shared.LineRef;
import com.hagglemaster.game.shared.Money;
import com.hagglemaster.game.shared.PlayerId;
import com.hagglemaster.game.shared.SeededRandom;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Going home: the day ends, mom judges it, the piggy bank and stats change, all in one transaction
 * (ADR-18).
 */
@Service
@Transactional
class HomeService implements Home {

  private final MarketDays days;
  private final Players players;
  private final DayResultRepository results;
  private final GameContent content;
  private final HomeJudge judge;
  private final Clock clock;

  HomeService(
      MarketDays days,
      Players players,
      DayResultRepository results,
      GameContent content,
      Clock clock) {
    this.days = days;
    this.players = players;
    this.results = results;
    this.content = content;
    this.judge = new HomeJudge(content.outcomes());
    this.clock = clock;
  }

  @Override
  public DayResult goHome(PlayerId playerId, UUID dayId) {
    MarketDays.Departure departure = days.finish(playerId, dayId);
    DaySnapshot day = departure.day();
    List<HomeJudge.ListItem> items = listItems(day);
    if (!departure.wasShopping()) {
      HomeJudge.Judgement judgement =
          results
              .findById(dayId)
              .orElseThrow(() -> new IllegalStateException("Finished day has no result " + dayId))
              .toJudgement();
      return new DayResult(
          day,
          items,
          judgement,
          momLine(day, judgement),
          players.profile(playerId).piggyBalance(),
          List.of());
    }

    int arrival =
        Math.min(
            day.clock().minutes()
                + departure.minutesToEntrance()
                + content.layout().homeWalkMinutes(),
            GameClock.MINUTES_PER_DAY - 1);
    HomeJudge.Judgement judgement =
        judge.judge(
            day.seed(),
            items,
            day.budget(),
            GameClock.ofMinutes(arrival),
            day.deadline(),
            day.pickpocketLoss());
    results.saveAndFlush(new DayResultEntity(dayId, playerId.value(), judgement, clock.instant()));
    Money piggy =
        players.recordDay(
            playerId,
            new Players.DayRecord(
                judgement.verdict() == Verdict.PUNISHED,
                judgement.savings(),
                judgement.courtWins()));
    return new DayResult(day, items, judgement, momLine(day, judgement), piggy, departure.events());
  }

  private static List<HomeJudge.ListItem> listItems(DaySnapshot day) {
    return day.shoppingList().stream()
        .map(e -> new HomeJudge.ListItem(e.itemId(), marketPrice(day, e.itemId()), e.pricePaid()))
        .toList();
  }

  /** The day's market price is the same at every stall selling the item. */
  private static Money marketPrice(DaySnapshot day, String itemId) {
    return day.stalls().stream()
        .flatMap(s -> s.offers().stream())
        .filter(o -> o.itemId().equals(itemId))
        .map(DaySnapshot.Offer::marketPrice)
        .findFirst()
        .orElseThrow(() -> new IllegalStateException("No stall sells " + itemId));
  }

  private LineRef momLine(DaySnapshot day, HomeJudge.Judgement judgement) {
    String base = "mom." + judgement.momSituation();
    int count = content.dialogue().lineCounts().getOrDefault(base, 1);
    return LineRef.pick(base, count, SeededRandom.forPurpose(day.seed(), "home:mom"), Map.of());
  }
}
