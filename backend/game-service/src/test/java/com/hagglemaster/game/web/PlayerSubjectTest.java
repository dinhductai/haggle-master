package com.hagglemaster.game.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class PlayerSubjectTest {

  @Test
  void guestHasNoDisplayName() {
    assertThat(new PlayerSubject("guest:1").displayName()).isNull();
  }

  @Test
  void blankDisplayNameBecomesNull() {
    assertThat(new PlayerSubject("user-1", "   ").displayName()).isNull();
  }

  @Test
  void displayNameIsTrimmed() {
    assertThat(new PlayerSubject("user-1", "  Tài  ").displayName()).isEqualTo("Tài");
  }

  @Test
  void longDisplayNameIsCutToSixtyCharactersWithoutSplittingOne() {
    String name = "😀".repeat(70);

    String cut = new PlayerSubject("user-1", name).displayName();

    assertThat(cut.codePointCount(0, cut.length())).isEqualTo(PlayerSubject.MAX_DISPLAY_NAME);
    assertThat(cut).isEqualTo("😀".repeat(PlayerSubject.MAX_DISPLAY_NAME));
  }

  @Test
  void subjectLongerThanTheColumnIsRefused() {
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new PlayerSubject("x".repeat(PlayerSubject.MAX_LENGTH + 1)));
  }
}
