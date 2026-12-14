package com.hagglemaster.game.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class SeededRandomTest {

  private static final long SEED = 20261214L;

  @Test
  void sameSeedAndPurposeGiveTheSameSequence() {
    assertThat(draws(SeededRandom.forPurpose(SEED, "weather")))
        .isEqualTo(draws(SeededRandom.forPurpose(SEED, "weather")));
  }

  @Test
  void differentPurposesGiveDifferentSequences() {
    assertThat(draws(SeededRandom.forPurpose(SEED, "weather")))
        .isNotEqualTo(draws(SeededRandom.forPurpose(SEED, "stall:ba-tu-beef")));
    assertThat(draws(SeededRandom.forPurpose(SEED, "stall:ba-tu-beef")))
        .isNotEqualTo(draws(SeededRandom.forPurpose(SEED, "stall:co-hoa-fish")));
  }

  @Test
  void differentSeedsGiveDifferentSequences() {
    assertThat(draws(SeededRandom.forPurpose(SEED, "weather")))
        .isNotEqualTo(draws(SeededRandom.forPurpose(SEED + 1, "weather")));
  }

  @Test
  void drawingFromOnePurposeDoesNotShiftAnother() {
    List<Double> weatherAlone = draws(SeededRandom.forPurpose(SEED, "weather"));

    draws(SeededRandom.forPurpose(SEED, "stall:ba-tu-beef")); // visit a stall first
    List<Double> weatherAfterStall = draws(SeededRandom.forPurpose(SEED, "weather"));

    assertThat(weatherAfterStall).isEqualTo(weatherAlone);
  }

  @Test
  void hashIsFixedSoSavedDaysReplay() {
    // FNV-1a 64 reference values; a change here breaks replay of stored seeds.
    assertThat(SeededRandom.hash("")).isEqualTo(0xcbf29ce484222325L);
    assertThat(SeededRandom.hash("a")).isEqualTo(0xaf63dc4c8601ec8cL);
  }

  @Test
  void uniformStaysInRange() {
    SeededRandom random = SeededRandom.forPurpose(SEED, "mood");

    IntStream.range(0, 1_000)
        .mapToDouble(i -> random.uniform(-0.02, 0.02))
        .forEach(mood -> assertThat(mood).isBetween(-0.02, 0.02).isNotEqualTo(0.02));
  }

  @Test
  void chanceHandlesTheEdges() {
    SeededRandom random = SeededRandom.forPurpose(SEED, "flags");

    assertThat(IntStream.range(0, 100).allMatch(i -> random.chance(1.0))).isTrue();
    assertThat(IntStream.range(0, 100).noneMatch(i -> random.chance(0.0))).isTrue();
    assertThatThrownBy(() -> random.chance(1.5)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void pickRejectsEmptyList() {
    SeededRandom random = SeededRandom.forPurpose(SEED, "outcome");

    assertThat(random.pick(List.of("GOOD_JOB"))).isEqualTo("GOOD_JOB");
    assertThatThrownBy(() -> random.pick(List.of())).isInstanceOf(IllegalArgumentException.class);
  }

  private static List<Double> draws(SeededRandom random) {
    return IntStream.range(0, 5).mapToObj(i -> random.uniform(0, 1)).toList();
  }
}
