package com.hagglemaster.game.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class GameClockTest {

  @ParameterizedTest(name = "{0} = {1} minutes")
  @CsvSource({"00:00, 0", "07:00, 420", "16:45, 1005", "23:59, 1439"})
  void parsesAndFormatsHhMm(String hhmm, int minutes) {
    GameClock clock = GameClock.parse(hhmm);

    assertThat(clock.minutes()).isEqualTo(minutes);
    assertThat(clock).hasToString(hhmm);
  }

  @ParameterizedTest
  @ValueSource(strings = {"7:00", "24:00", "16:60", "4:45pm", "", " 07:00"})
  void rejectsMalformedClock(String hhmm) {
    assertThatThrownBy(() -> GameClock.parse(hhmm)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void rejectsNullAndValuesOutsideOneDay() {
    assertThatThrownBy(() -> GameClock.parse(null)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> GameClock.ofMinutes(-1)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> GameClock.ofMinutes(1440))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> GameClock.parse("23:55").plusMinutes(5))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void comparisonAtTheBoundary() {
    GameClock closing = GameClock.parse("16:45");

    assertThat(GameClock.parse("16:44").isBefore(closing)).isTrue();
    assertThat(closing.isBefore(closing)).isFalse();
    assertThat(closing.isAtOrAfter(closing)).isTrue();
    assertThat(GameClock.parse("16:30").plusMinutes(15)).isEqualTo(closing);
  }
}
