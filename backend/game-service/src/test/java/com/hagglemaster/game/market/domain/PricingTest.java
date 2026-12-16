package com.hagglemaster.game.market.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hagglemaster.game.content.SellerCatalog;
import com.hagglemaster.game.content.SellerCatalog.BannedPolicy;
import com.hagglemaster.game.content.SellerCatalog.Globals;
import com.hagglemaster.game.content.SellerCatalog.PersonalityParams;
import com.hagglemaster.game.shared.Money;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PricingTest {

  private static final Globals GLOBALS =
      new Globals(
          0.85,
          0.02,
          2,
          1.10,
          BannedPolicy.SWITCH_STALL,
          1.25,
          new SellerCatalog.RandomEventOdds(0.10, 10, 0.15, 20_000));
  private static final PersonalityParams BRASH =
      new PersonalityParams(1.12, 0.97, 0.7, 0.35, 0.02, 2);

  @Test
  void documentedBeefCaseAtNeutralMood() {
    // docs/09-testing.md: beef 125,000, BRASH, mood 0 -> ask 140,000, threshold 121,000, cost
    // 106,000
    Pricing.Offer offer = Pricing.offer(Money.of(125_000), BRASH, GLOBALS, 0);

    assertThat(offer.initialAsk()).isEqualTo(Money.of(140_000));
    assertThat(offer.threshold()).isEqualTo(Money.of(121_000));
    assertThat(offer.cost()).isEqualTo(Money.of(106_000));
  }

  @Test
  void moodMovesAskAndThresholdButNotCost() {
    Pricing.Offer high = Pricing.offer(Money.of(125_000), BRASH, GLOBALS, 0.02);
    Pricing.Offer low = Pricing.offer(Money.of(125_000), BRASH, GLOBALS, -0.02);

    assertThat(high.initialAsk()).isEqualTo(Money.of(143_000)); // 142,800 up
    assertThat(high.threshold()).isEqualTo(Money.of(124_000)); // 123,675
    assertThat(low.initialAsk()).isEqualTo(Money.of(138_000)); // 137,200 up
    assertThat(low.threshold()).isEqualTo(Money.of(119_000)); // 118,825
    assertThat(high.cost()).isEqualTo(low.cost()).isEqualTo(Money.of(106_000));
  }

  @Test
  void refusesPricesThatBreakTheInvariant() {
    PersonalityParams askBelowThreshold = new PersonalityParams(0.95, 0.97, 0.7, 0.35, 0.02, 2);

    assertThatThrownBy(() -> Pricing.offer(Money.of(125_000), askBelowThreshold, GLOBALS, 0))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("invariant");
  }

  @ParameterizedTest(name = "budget for list total {0} = {1}")
  @CsvSource({"190000, 200000", "200000, 210000", "171000, 180000", "10000, 20000"})
  void budgetAddsFivePercentAndRoundsUpToTenThousand(long total, long expected) {
    assertThat(Pricing.budget(total)).isEqualTo(Money.of(expected));
  }

  @Test
  void marketPriceAppliesTheDeviation() {
    assertThat(Pricing.marketPrice(125_000, 0.06)).isEqualTo(Money.of(133_000)); // 132,500 up
    assertThat(Pricing.marketPrice(125_000, -0.06)).isEqualTo(Money.of(118_000)); // 117,500 up
  }
}
