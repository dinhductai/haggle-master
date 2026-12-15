package com.hagglemaster.game.courtroom.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.hagglemaster.game.content.Personality;
import com.hagglemaster.game.shared.Money;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DialoguePickerTest {

  private static final Map<String, Integer> COUNTS =
      Map.of(
          "seller.absurd.BRASH", 2,
          "seller.counter.BRASH", 2,
          "seller.banned.BRASH", 1,
          "judge.absurd", 1,
          "judge.banned", 1);

  private final DialoguePicker picker = new DialoguePicker(COUNTS);
  private final DialoguePicker.Step step = new DialoguePicker.Step(7L, UUID.randomUUID(), 3);

  @Test
  void absurdOfferGetsSellerAndJudgeAndLaughingCats() {
    Reaction reaction =
        picker.react(
            Outcome.OFFER_ABSURD,
            SessionStatus.OPEN,
            Personality.BRASH,
            step,
            Money.of(50_000),
            Money.of(140_000));

    assertThat(reaction.sellerLine().key()).matches("seller\\.absurd\\.BRASH\\.[01]");
    assertThat(reaction.sellerLine().params()).containsEntry("amount", 50_000L);
    assertThat(reaction.judgeLine().key()).isEqualTo("judge.absurd.0");
    assertThat(reaction.catsLaugh()).isTrue();
    assertThat(reaction.heartLost()).isTrue();
  }

  @Test
  void counterOfferNamesTheNewAskAndTheJudgeStaysQuiet() {
    Reaction reaction =
        picker.react(
            Outcome.OFFER_COUNTERED,
            SessionStatus.OPEN,
            Personality.BRASH,
            step,
            Money.of(121_000),
            Money.of(134_000));

    assertThat(reaction.sellerLine().key()).startsWith("seller.counter.BRASH.");
    assertThat(reaction.sellerLine().params()).containsEntry("ask", 134_000L);
    assertThat(reaction.judgeLine()).isNull();
    assertThat(reaction.catsLaugh()).isFalse();
  }

  @Test
  void aBanOverridesTheOutcomeLines() {
    Reaction reaction =
        picker.react(
            Outcome.OFFER_ABSURD,
            SessionStatus.BANNED,
            Personality.BRASH,
            step,
            Money.of(50_000),
            Money.of(140_000));

    assertThat(reaction.sellerLine().key()).isEqualTo("seller.banned.BRASH.0");
    assertThat(reaction.judgeLine().key()).isEqualTo("judge.banned.0");
  }

  @Test
  void sameStepPicksTheSameLine() {
    Reaction first =
        picker.react(
            Outcome.OFFER_COUNTERED,
            SessionStatus.OPEN,
            Personality.BRASH,
            step,
            Money.of(121_000),
            Money.of(134_000));
    Reaction again =
        picker.react(
            Outcome.OFFER_COUNTERED,
            SessionStatus.OPEN,
            Personality.BRASH,
            step,
            Money.of(121_000),
            Money.of(134_000));

    assertThat(again).isEqualTo(first);
  }
}
