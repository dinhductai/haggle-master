package com.hagglemaster.game.home.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.hagglemaster.game.content.Outcomes;
import com.hagglemaster.game.shared.GameClock;
import com.hagglemaster.game.shared.Money;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The "Về nhà" table of docs/09-testing.md. */
class HomeJudgeTest {

  private static final Outcomes OUTCOMES =
      new Outcomes(
          List.of("BROOM_CHASE", "DISHES_THREE_DAYS"),
          List.of("FACE_THE_WALL"),
          List.of("GOOD_JOB"));
  private static final GameClock DEADLINE = GameClock.ofMinutes(1110);
  private static final GameClock ON_TIME = GameClock.ofMinutes(1078);
  private static final Money BUDGET = Money.of(200_000);

  private final HomeJudge judge = new HomeJudge(OUTCOMES);

  private static HomeJudge.ListItem bought(String id, long market, long paid) {
    return new HomeJudge.ListItem(id, Money.of(market), Money.of(paid));
  }

  /** The mockup day: market 190,000, paid 176,000. */
  private static final List<HomeJudge.ListItem> MOCKUP =
      List.of(
          bought("beef", 125_000, 118_000),
          bought("carp", 55_000, 50_000),
          bought("water-spinach", 10_000, 8_000));

  @Test
  void everythingBoughtCheaperAndOnTimeIsPraised() {
    HomeJudge.Judgement result = judge.judge(1L, MOCKUP, BUDGET, ON_TIME, DEADLINE);

    assertThat(result.verdict()).isEqualTo(Verdict.PRAISED);
    assertThat(result.reasons()).isEmpty();
    assertThat(result.outcome()).isEqualTo("GOOD_JOB");
    assertThat(result.totalMarket()).isEqualTo(Money.of(190_000));
    assertThat(result.totalPaid()).isEqualTo(Money.of(176_000));
    assertThat(result.changeToMom()).isEqualTo(Money.of(10_000));
    assertThat(result.savings()).isEqualTo(Money.of(14_000));
    assertThat(result.courtWins()).isEqualTo(3);
    assertThat(result.momSituation()).isEqualTo("praised");
  }

  @Test
  void aSmallTheftComesOutOfTheSavings() {
    // Saved 14,000; the pickpocket took 10,000. Mom still gets the change she expects.
    HomeJudge.Judgement result =
        judge.judge(1L, MOCKUP, BUDGET, ON_TIME, DEADLINE, Money.of(10_000));

    assertThat(result.verdict()).isEqualTo(Verdict.PRAISED);
    assertThat(result.totalPaid()).isEqualTo(Money.of(176_000));
    assertThat(result.changeToMom()).isEqualTo(Money.of(10_000));
    assertThat(result.savings()).isEqualTo(Money.of(4_000));
  }

  @Test
  void aTheftBiggerThanTheSavingsLooksLikeOverpaying() {
    // Saved 14,000; the pickpocket took 20,000: mom gets 6,000 less change than the market price.
    HomeJudge.Judgement result =
        judge.judge(1L, MOCKUP, BUDGET, ON_TIME, DEADLINE, Money.of(20_000));

    assertThat(result.verdict()).isEqualTo(Verdict.PUNISHED);
    assertThat(result.reasons()).containsExactly(Reason.OVERPAID);
    assertThat(result.changeToMom()).isEqualTo(Money.of(4_000));
    assertThat(result.savings()).isEqualTo(Money.ZERO);
    assertThat(result.momSituation()).isEqualTo("overpaid");
  }

  @Test
  void aMissingItemIsPunishedWithoutSavings() {
    List<HomeJudge.ListItem> items =
        List.of(
            bought("beef", 125_000, 118_000),
            new HomeJudge.ListItem("carp", Money.of(55_000), null));

    HomeJudge.Judgement result = judge.judge(1L, items, BUDGET, ON_TIME, DEADLINE);

    assertThat(result.verdict()).isEqualTo(Verdict.PUNISHED);
    assertThat(result.reasons()).containsExactly(Reason.MISSING_ITEM);
    assertThat(result.savings()).isEqualTo(Money.ZERO);
    assertThat(result.totalMarket()).isEqualTo(Money.of(125_000));
    assertThat(result.changeToMom()).isEqualTo(Money.of(82_000)); // budget - paid
    assertThat(result.outcome()).isIn("BROOM_CHASE", "DISHES_THREE_DAYS");
    assertThat(result.momSituation()).isEqualTo("missingItem");
  }

  @Test
  void payingMoreThanTheMarketInTotalIsPunished() {
    List<HomeJudge.ListItem> items =
        List.of(bought("beef", 125_000, 135_000), bought("carp", 55_000, 50_000));

    HomeJudge.Judgement result = judge.judge(1L, items, BUDGET, ON_TIME, DEADLINE);

    assertThat(result.reasons()).containsExactly(Reason.OVERPAID);
    assertThat(result.savings()).isEqualTo(Money.ZERO);
    assertThat(result.changeToMom()).isEqualTo(Money.of(15_000));
    assertThat(result.courtWins()).isEqualTo(1);
  }

  @Test
  void lateAlwaysFacesTheWall() {
    for (long seed = 0; seed < 50; seed++) {
      HomeJudge.Judgement result =
          judge.judge(seed, MOCKUP, BUDGET, GameClock.ofMinutes(1111), DEADLINE);

      assertThat(result.verdict()).isEqualTo(Verdict.PUNISHED);
      assertThat(result.reasons()).containsExactly(Reason.LATE);
      assertThat(result.outcome()).isEqualTo("FACE_THE_WALL");
      assertThat(result.late()).isTrue();
      assertThat(result.momSituation()).isEqualTo("late");
    }
  }

  @Test
  void arrivingExactlyAtTheDeadlineIsOnTime() {
    HomeJudge.Judgement result = judge.judge(1L, MOCKUP, BUDGET, DEADLINE, DEADLINE);

    assertThat(result.late()).isFalse();
  }

  @Test
  void reasonsStackAndLateComesFirst() {
    List<HomeJudge.ListItem> items =
        List.of(
            bought("beef", 125_000, 140_000),
            new HomeJudge.ListItem("carp", Money.of(55_000), null));

    HomeJudge.Judgement result =
        judge.judge(1L, items, BUDGET, GameClock.ofMinutes(1200), DEADLINE);

    assertThat(result.reasons()).containsExactly(Reason.LATE, Reason.MISSING_ITEM, Reason.OVERPAID);
  }

  @Test
  void theOutcomeDependsOnlyOnTheSeed() {
    List<HomeJudge.ListItem> items = List.of(bought("beef", 125_000, 140_000));

    assertThat(judge.judge(9L, items, BUDGET, ON_TIME, DEADLINE).outcome())
        .isEqualTo(judge.judge(9L, items, BUDGET, ON_TIME, DEADLINE).outcome());
  }
}
