package com.hagglemaster.game.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MoneyTest {

  @ParameterizedTest(name = "round1000({0}) = {1}")
  @CsvSource({
    "121249, 121000",
    "121500, 122000", // exactly half rounds up
    "121499.99, 121000",
    "0, 0",
    "499, 0",
    "500, 1000",
  })
  void round1000RoundsToNearestWithHalfUp(double raw, long expected) {
    assertThat(Money.round1000(raw)).isEqualTo(Money.of(expected));
  }

  @ParameterizedTest(name = "roundUp1000({0}) = {1}")
  @CsvSource({"133350, 134000", "134000, 134000", "1, 1000", "0, 0"})
  void roundUp1000AlwaysRoundsUp(double raw, long expected) {
    assertThat(Money.roundUp1000(raw)).isEqualTo(Money.of(expected));
  }

  @Test
  void floatingPointNoiseDoesNotChangeTheDocumentedBeefPrices() {
    // docs/03-domain-rules.md: beef market price 125,000, BRASH, mood 0.
    assertThat(Money.roundUp1000(125_000 * 1.12)).isEqualTo(Money.of(140_000));
    assertThat(Money.round1000(125_000 * 0.97)).isEqualTo(Money.of(121_000));
    assertThat(Money.round1000(125_000 * 0.85)).isEqualTo(Money.of(106_000));
  }

  @Test
  void roundUpToTenThousandForMomsBudget() {
    // Market prices 190,000 * 1.05 = 199,500 -> budget 200,000.
    assertThat(Money.roundUp(190_000 * 1.05, 10_000)).isEqualTo(Money.of(200_000));
  }

  @Test
  void rejectsAmountsThatAreNotWholeThousandsOrNegative() {
    assertThatThrownBy(() -> Money.of(1_500)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> Money.of(-1_000)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> Money.round1000(Double.NaN))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> Money.roundUp(1_000, 500))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void arithmeticAndComparison() {
    Money ask = Money.of(140_000);
    Money offer = Money.of(121_000);

    assertThat(ask.minus(offer)).isEqualTo(Money.of(19_000));
    assertThat(ask.plus(offer)).isEqualTo(Money.of(261_000));
    assertThat(Money.max(ask, offer)).isEqualTo(ask);
    assertThat(offer.isLessThan(ask)).isTrue();
    assertThat(ask.isGreaterThan(offer)).isTrue();
    assertThatThrownBy(() -> offer.minus(ask)).isInstanceOf(IllegalArgumentException.class);
  }
}
