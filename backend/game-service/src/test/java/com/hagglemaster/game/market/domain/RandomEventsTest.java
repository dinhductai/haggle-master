package com.hagglemaster.game.market.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.hagglemaster.game.content.SellerCatalog.RandomEventOdds;
import com.hagglemaster.game.market.domain.RandomEvents.Outcome;
import com.hagglemaster.game.market.domain.RandomEvents.Today;
import com.hagglemaster.game.market.domain.RandomEvents.Walk;
import com.hagglemaster.game.shared.GameClock;
import com.hagglemaster.game.shared.Money;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;

class RandomEventsTest {

  private static final Today NOTHING_YET = new Today(false, false);
  private static final Money CASH = Money.of(150_000);

  private final RandomEvents always = new RandomEvents(new RandomEventOdds(1, 10, 1, 20_000));
  private final RandomEvents never = new RandomEvents(new RandomEventOdds(0, 10, 0, 20_000));
  private final RandomEvents usual = new RandomEvents(new RandomEventOdds(0.10, 10, 0.15, 20_000));

  @Test
  void gossipCostsMinutesOnTheWayToAStall() {
    Outcome outcome = always.roll(1, toStall(false), NOTHING_YET, CASH);

    assertThat(outcome.gossip()).isTrue();
    assertThat(outcome.extraMinutes()).isEqualTo(10);
    assertThat(outcome.pickpocket()).isFalse();
  }

  @Test
  void gossipHappensOnceADayAndNeverOnTheWayHome() {
    assertThat(always.roll(1, toStall(false), new Today(true, false), CASH).gossip()).isFalse();
    assertThat(always.roll(1, home(false), NOTHING_YET, CASH).gossip()).isFalse();
  }

  @Test
  void pickpocketOnlyOnTheStairs() {
    assertThat(always.roll(1, toStall(true), NOTHING_YET, CASH).stolen())
        .isEqualTo(Money.of(20_000));
    assertThat(always.roll(1, home(true), NOTHING_YET, CASH).stolen()).isEqualTo(Money.of(20_000));
    assertThat(always.roll(1, toStall(false), NOTHING_YET, CASH).pickpocket()).isFalse();
  }

  @Test
  void pickpocketHappensOnceADayAndTakesAtMostWhatIsLeft() {
    assertThat(always.roll(1, toStall(true), new Today(false, true), CASH).pickpocket()).isFalse();
    assertThat(always.roll(1, toStall(true), NOTHING_YET, Money.of(15_000)).stolen())
        .isEqualTo(Money.of(15_000));
    assertThat(always.roll(1, toStall(true), NOTHING_YET, Money.ZERO).pickpocket()).isFalse();
  }

  @Test
  void zeroChanceMeansNothingHappens() {
    Outcome outcome = never.roll(1, toStall(true), NOTHING_YET, CASH);

    assertThat(outcome.gossip()).isFalse();
    assertThat(outcome.pickpocket()).isFalse();
    assertThat(outcome.extraMinutes()).isZero();
  }

  @Test
  void theSameWalkOnTheSameDayReplaysTheSameEvents() {
    LongStream.range(0, 200)
        .forEach(
            seed ->
                assertThat(usual.roll(seed, toStall(true), NOTHING_YET, CASH))
                    .isEqualTo(usual.roll(seed, toStall(true), NOTHING_YET, CASH)));
  }

  @Test
  void oddsMatchTheContentOverManyDays() {
    int days = 20_000;
    long gossips =
        LongStream.range(0, days)
            .filter(seed -> usual.roll(seed, toStall(true), NOTHING_YET, CASH).gossip())
            .count();
    long pickpockets =
        LongStream.range(0, days)
            .filter(seed -> usual.roll(seed, toStall(true), NOTHING_YET, CASH).pickpocket())
            .count();

    assertThat(gossips / (double) days).isBetween(0.09, 0.11);
    assertThat(pickpockets / (double) days).isBetween(0.14, 0.16);
  }

  @Test
  void eachWalkRollsAgain() {
    long differentAtAnotherMinute =
        LongStream.range(0, 2_000)
            .filter(
                seed ->
                    usual.roll(seed, toStall(true), NOTHING_YET, CASH).gossip()
                        != usual
                            .roll(
                                seed,
                                new Walk("ba-tu-beef", GameClock.parse("16:45"), true, true),
                                NOTHING_YET,
                                CASH)
                            .gossip())
            .count();

    assertThat(differentAtAnotherMinute).isPositive();
  }

  private static Walk toStall(boolean stairs) {
    return new Walk("ba-tu-beef", GameClock.parse("16:40"), true, stairs);
  }

  private static Walk home(boolean stairs) {
    return new Walk("entrance", GameClock.parse("17:30"), false, stairs);
  }
}
