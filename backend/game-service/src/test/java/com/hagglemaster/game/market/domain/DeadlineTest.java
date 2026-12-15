package com.hagglemaster.game.market.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hagglemaster.game.shared.ErrorCode;
import com.hagglemaster.game.shared.GameClock;
import com.hagglemaster.game.shared.GameException;
import org.junit.jupiter.api.Test;

class DeadlineTest {

  private static final GameClock DEADLINE = GameClock.parse("18:30");

  @Test
  void actionsAreAllowedBeforeTheDeadline() {
    assertThatCode(() -> Deadline.requireBefore(GameClock.parse("18:29"), DEADLINE))
        .doesNotThrowAnyException();
  }

  @Test
  void theDeadlineMinuteItselfIsTooLate() {
    assertThatThrownBy(() -> Deadline.requireBefore(DEADLINE, DEADLINE))
        .isInstanceOfSatisfying(
            GameException.class, e -> assertThat(e.code()).isEqualTo(ErrorCode.DEADLINE_PASSED));
  }
}
