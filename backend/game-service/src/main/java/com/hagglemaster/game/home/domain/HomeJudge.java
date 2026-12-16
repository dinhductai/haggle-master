package com.hagglemaster.game.home.domain;

import com.hagglemaster.game.content.Outcomes;
import com.hagglemaster.game.shared.GameClock;
import com.hagglemaster.game.shared.Money;
import com.hagglemaster.game.shared.SeededRandom;
import java.util.ArrayList;
import java.util.List;

/** Mom checks the shopping (docs/03-domain-rules.md section 7). Pure: same inputs, same result. */
public final class HomeJudge {

  private final Outcomes outcomes;

  public HomeJudge(Outcomes outcomes) {
    this.outcomes = outcomes;
  }

  /** A day without a pickpocket. */
  public Judgement judge(
      long daySeed, List<ListItem> items, Money budget, GameClock arrival, GameClock deadline) {
    return judge(daySeed, items, budget, arrival, deadline, Money.ZERO);
  }

  /**
   * @param items every item on mom's list, bought or not
   * @param arrival minute the player reaches home
   * @param stolen cash the pickpocket took. Mom does not know about it: she only sees less change,
   *     as if the shopping had cost more, so it comes out of the savings first and can make the day
   *     count as overpaid.
   */
  public Judgement judge(
      long daySeed,
      List<ListItem> items,
      Money budget,
      GameClock arrival,
      GameClock deadline,
      Money stolen) {
    Money totalMarket = Money.ZERO;
    Money totalPaid = Money.ZERO;
    boolean missing = false;
    int courtWins = 0;
    for (ListItem item : items) {
      if (item.pricePaid() == null) {
        missing = true;
        continue;
      }
      totalMarket = totalMarket.plus(item.marketPrice());
      totalPaid = totalPaid.plus(item.pricePaid());
      if (item.pricePaid().isLessThan(item.marketPrice())) {
        courtWins++;
      }
    }
    boolean late = arrival.minutes() > deadline.minutes();

    List<Reason> reasons = new ArrayList<>();
    if (late) {
      reasons.add(Reason.LATE);
    }
    if (missing) {
      reasons.add(Reason.MISSING_ITEM);
    }
    Money spent = totalPaid.plus(stolen); // what the missing cash looks like to mom
    if (spent.isGreaterThan(totalMarket)) {
      reasons.add(Reason.OVERPAID);
    }
    Verdict verdict = reasons.isEmpty() ? Verdict.PRAISED : Verdict.PUNISHED;
    boolean praised = verdict == Verdict.PRAISED;

    List<String> pool = late ? outcomes.late() : praised ? outcomes.praised() : outcomes.punished();
    String outcome = SeededRandom.forPurpose(daySeed, "home:outcome").pick(pool);
    Money savings = praised ? totalMarket.minus(spent) : Money.ZERO;
    Money changeToMom = budget.minus(praised ? totalMarket : spent);
    return new Judgement(
        verdict,
        reasons,
        outcome,
        totalMarket,
        totalPaid,
        changeToMom,
        savings,
        arrival,
        late,
        courtWins);
  }

  /** One line of mom's list; {@code pricePaid} is null when the item was not bought. */
  public record ListItem(String itemId, Money marketPrice, Money pricePaid) {}

  /**
   * @param courtWins items bought below the market price
   */
  public record Judgement(
      Verdict verdict,
      List<Reason> reasons,
      String outcome,
      Money totalMarket,
      Money totalPaid,
      Money changeToMom,
      Money savings,
      GameClock arrival,
      boolean late,
      int courtWins) {

    public Judgement {
      reasons = List.copyOf(reasons);
    }

    /** Mom's line key: praise, or the first reason she brings up. */
    public String momSituation() {
      if (reasons.isEmpty()) {
        return "praised";
      }
      return switch (reasons.getFirst()) {
        case LATE -> "late";
        case MISSING_ITEM -> "missingItem";
        case OVERPAID -> "overpaid";
      };
    }
  }
}
