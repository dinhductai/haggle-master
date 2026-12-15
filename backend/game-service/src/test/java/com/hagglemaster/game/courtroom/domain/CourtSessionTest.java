package com.hagglemaster.game.courtroom.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hagglemaster.game.shared.ErrorCode;
import com.hagglemaster.game.shared.GameException;
import com.hagglemaster.game.shared.Money;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * The "Giá và phiên tòa" table of docs/09-testing.md: beef at market price 125,000, BRASH seller,
 * mood 0, so ask 140,000, threshold 121,000, cost 106,000.
 */
class CourtSessionTest {

  private static final double BRASH_DROP = 0.7;
  private static final double SWEET_TALK = 1.25;

  private static Terms brash(double dropFactor, long cashLeft) {
    return new Terms(
        Money.of(125_000), Money.of(106_000), 0.35, 0.02, 2, dropFactor, Money.of(cashLeft));
  }

  private static final Terms BRASH = brash(BRASH_DROP, 200_000);

  private static CourtSession beefAtBaTu() {
    return CourtSession.open(
        UUID.randomUUID(),
        UUID.randomUUID(),
        "ba-tu-beef",
        "beef",
        Money.of(140_000),
        Money.of(121_000),
        2);
  }

  @Test
  void absurdOfferCostsDignityAndKeepsTheAsk() {
    CourtSession session = beefAtBaTu();

    assertThat(session.offer(Money.of(50_000), BRASH)).isEqualTo(Outcome.OFFER_ABSURD);
    assertThat(session.dignity()).isEqualTo(1);
    assertThat(session.currentAsk()).isEqualTo(Money.of(140_000));
    assertThat(session.status()).isEqualTo(SessionStatus.OPEN);
  }

  @Test
  void twoAbsurdOffersBanThePlayer() {
    CourtSession session = beefAtBaTu();
    session.offer(Money.of(50_000), BRASH);

    assertThat(session.offer(Money.of(60_000), BRASH)).isEqualTo(Outcome.OFFER_ABSURD);
    assertThat(session.dignity()).isZero();
    assertThat(session.status()).isEqualTo(SessionStatus.BANNED);
    assertThatThrownBy(() -> session.offer(Money.of(130_000), BRASH))
        .isInstanceOfSatisfying(
            GameException.class, e -> assertThat(e.code()).isEqualTo(ErrorCode.SESSION_NOT_OPEN));
  }

  @Test
  void offerAboveThresholdPlusMarginIsAccepted() {
    // 125,000 >= 121,000 + 0.02 x 125,000 = 123,500
    CourtSession session = beefAtBaTu();

    assertThat(session.offer(Money.of(125_000), BRASH)).isEqualTo(Outcome.OFFER_ACCEPTED);
    assertThat(session.status()).isEqualTo(SessionStatus.BOUGHT);
    assertThat(session.pricePaid()).isEqualTo(Money.of(125_000));
  }

  @Test
  void offerAtThresholdIsCountered() {
    // roundUp1000(140,000 - 19,000 x 0.35) = roundUp1000(133,350) = 134,000
    CourtSession session = beefAtBaTu();

    assertThat(session.offer(Money.of(121_000), BRASH)).isEqualTo(Outcome.OFFER_COUNTERED);
    assertThat(session.currentAsk()).isEqualTo(Money.of(134_000));
    assertThat(session.counterCount()).isEqualTo(1);
  }

  @Test
  void pastPatienceTheAskIsFinal() {
    CourtSession session = beefAtBaTu();
    session.offer(Money.of(121_000), BRASH); // 134,000
    session.offer(Money.of(121_000), BRASH); // 130,000 (129,450 up), patience used up
    Money ask = session.currentAsk();

    assertThat(session.offer(Money.of(121_000), BRASH)).isEqualTo(Outcome.OFFER_FINAL);
    assertThat(session.currentAsk()).isEqualTo(ask);
    assertThat(session.counterCount()).isEqualTo(2);
  }

  @Test
  void offerAtOrAboveTheAskBuysAtTheAsk() {
    CourtSession session = beefAtBaTu();

    assertThat(session.offer(Money.of(150_000), BRASH)).isEqualTo(Outcome.ACCEPTED_ASK);
    assertThat(session.pricePaid()).isEqualTo(Money.of(140_000));
  }

  @Test
  void offerOneStepBelowTheAskIsAccepted() {
    CourtSession session = beefAtBaTu();
    session.offer(Money.of(121_000), BRASH); // ask 134,000

    assertThat(session.offer(Money.of(133_000), BRASH)).isEqualTo(Outcome.OFFER_ACCEPTED);
    assertThat(session.pricePaid()).isEqualTo(Money.of(133_000));
  }

  @Test
  void validComplaintLowersThresholdAndAsk() {
    // market-closing, dropPercent 4: ask 140,000 - 5,000 = 135,000;
    // threshold 121,000 - round1000(125,000 x 4% x 0.7 = 3,500) = 117,000
    CourtSession session = beefAtBaTu();

    assertThat(session.complain("market-closing", 4, true, BRASH))
        .isEqualTo(Outcome.COMPLAINT_VALID);
    assertThat(session.currentAsk()).isEqualTo(Money.of(135_000));
    assertThat(session.threshold()).isEqualTo(Money.of(117_000));
    assertThat(session.dignity()).isEqualTo(2);
  }

  @Test
  void sweetTalkMultipliesTheThresholdDrop() {
    // dropPercent 6: 125,000 x 6% x 0.7 = 5,250 -> 5,000; with x1.25 = 6,562.5 -> 7,000
    CourtSession plain = beefAtBaTu();
    CourtSession sweet = beefAtBaTu();

    plain.complain("rigged-scale", 6, true, BRASH);
    sweet.complain("rigged-scale", 6, true, brash(BRASH_DROP * SWEET_TALK, 200_000));

    assertThat(plain.threshold()).isEqualTo(Money.of(116_000));
    assertThat(sweet.threshold()).isEqualTo(Money.of(114_000));
  }

  @Test
  void invalidComplaintCostsDignityAndKeepsTheThreshold() {
    CourtSession session = beefAtBaTu();

    assertThat(session.complain("flies-everywhere", 4, false, BRASH))
        .isEqualTo(Outcome.COMPLAINT_INVALID);
    assertThat(session.dignity()).isEqualTo(1);
    assertThat(session.threshold()).isEqualTo(Money.of(121_000));
    assertThat(session.currentAsk()).isEqualTo(Money.of(140_000));
  }

  @Test
  void aComplaintCannotBeUsedTwice() {
    CourtSession session = beefAtBaTu();
    session.complain("market-closing", 4, true, BRASH);

    assertThatThrownBy(() -> session.complain("market-closing", 4, true, BRASH))
        .isInstanceOfSatisfying(
            GameException.class,
            e -> assertThat(e.code()).isEqualTo(ErrorCode.COMPLAINT_ALREADY_USED));
  }

  @Test
  void manyComplaintsNeverPushTheThresholdBelowCost() {
    CourtSession session = beefAtBaTu();
    Terms generous = brash(5.0, 200_000);
    for (int i = 0; i < 6; i++) {
      session.complain("complaint-" + i, 15, true, generous);
    }

    assertThat(session.threshold()).isEqualTo(Money.of(106_000));
    assertThat(session.currentAsk()).isGreaterThanOrEqualTo(session.threshold());
  }

  @Test
  void cheapItemStillDropsAtLeastOneThousand() {
    // water spinach 10,000, dropPercent 3, BRASH: 10,000 x 3% x 0.7 = 210 -> 0, so 1,000
    Terms veg =
        new Terms(Money.of(10_000), Money.of(9_000), 0.35, 0.02, 2, BRASH_DROP, Money.of(50_000));
    CourtSession session =
        CourtSession.open(
            UUID.randomUUID(),
            UUID.randomUUID(),
            "co-ba-veg",
            "water-spinach",
            Money.of(12_000),
            Money.of(10_000),
            2);

    session.complain("dusty-roadside", 3, true, veg);

    assertThat(session.threshold()).isEqualTo(Money.of(9_000));
  }

  @Test
  void pausedSessionKeepsItsStateWhenResumed() {
    CourtSession session = beefAtBaTu();
    session.offer(Money.of(50_000), BRASH);
    session.complain("market-closing", 4, true, BRASH);
    session.pause();

    assertThatThrownBy(() -> session.offer(Money.of(130_000), BRASH))
        .isInstanceOf(GameException.class);
    session.resume();

    assertThat(session.status()).isEqualTo(SessionStatus.OPEN);
    assertThat(session.dignity()).isEqualTo(1);
    assertThat(session.currentAsk()).isEqualTo(Money.of(135_000));
    assertThat(session.usedComplaints()).containsExactly("market-closing");
  }

  @Test
  void offerOrAcceptBeyondCashIsRefused() {
    CourtSession session = beefAtBaTu();
    Terms poor = brash(BRASH_DROP, 100_000);

    assertThatThrownBy(() -> session.offer(Money.of(125_000), poor))
        .isInstanceOfSatisfying(
            GameException.class, e -> assertThat(e.code()).isEqualTo(ErrorCode.INSUFFICIENT_CASH));
    assertThatThrownBy(() -> session.accept(poor))
        .isInstanceOfSatisfying(
            GameException.class, e -> assertThat(e.code()).isEqualTo(ErrorCode.INSUFFICIENT_CASH));
    assertThat(session.status()).isEqualTo(SessionStatus.OPEN);
  }

  @Test
  void acceptBuysAtTheCurrentAsk() {
    CourtSession session = beefAtBaTu();
    session.complain("market-closing", 4, true, BRASH);

    assertThat(session.accept(BRASH)).isEqualTo(Outcome.ACCEPTED_ASK);
    assertThat(session.pricePaid()).isEqualTo(Money.of(135_000));
  }
}
