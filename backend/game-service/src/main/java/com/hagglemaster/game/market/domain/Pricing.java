package com.hagglemaster.game.market.domain;

import com.hagglemaster.game.content.SellerCatalog.Globals;
import com.hagglemaster.game.content.SellerCatalog.PersonalityParams;
import com.hagglemaster.game.shared.Money;

/** Price formulas of docs/03-domain-rules.md section 3, steps 4, 7 and 8. */
public final class Pricing {

  static final double BUDGET_MARGIN = 1.05;
  static final long BUDGET_STEP = 10_000;

  private Pricing() {}

  /** Today's market price: {@code round1000(basePrice × (1 + deviation))}. */
  public static Money marketPrice(long basePrice, double deviation) {
    return Money.round1000(basePrice * (1 + deviation));
  }

  /**
   * Ask, threshold and cost of one item at one stall. The same mood moves ask and threshold; cost
   * ignores it. Throws if {@code cost ≤ threshold < initialAsk} does not hold, which content
   * validation is meant to rule out.
   */
  public static Offer offer(
      Money marketPrice, PersonalityParams params, Globals globals, double mood) {
    double price = marketPrice.vnd();
    Money initialAsk = Money.roundUp1000(price * params.askMarkup() * (1 + mood));
    Money threshold = Money.round1000(price * params.thresholdFactor() * (1 + mood));
    Money cost = Money.round1000(price * globals.costFactor());
    if (threshold.isLessThan(cost) || !threshold.isLessThan(initialAsk)) {
      throw new IllegalStateException(
          "Broken price invariant for market price "
              + marketPrice.vnd()
              + ": cost "
              + cost.vnd()
              + ", threshold "
              + threshold.vnd()
              + ", ask "
              + initialAsk.vnd());
    }
    return new Offer(marketPrice, initialAsk, threshold, cost);
  }

  /** Mom's budget: the list's market prices plus 5%, rounded up to 10,000. */
  public static Money budget(long totalMarketPrice) {
    return Money.roundUp(totalMarketPrice * BUDGET_MARGIN, BUDGET_STEP);
  }

  /** Prices of one item at one stall for the day; threshold and cost never leave the server. */
  public record Offer(Money marketPrice, Money initialAsk, Money threshold, Money cost) {}
}
