package com.hagglemaster.game.market.domain;

import com.hagglemaster.game.shared.ErrorCode;
import com.hagglemaster.game.shared.GameClock;
import com.hagglemaster.game.shared.GameException;

/** Once the clock reaches mom's deadline, the only action left is going home. */
public final class Deadline {

  private Deadline() {}

  public static void requireBefore(GameClock clock, GameClock deadline) {
    if (clock.isAtOrAfter(deadline)) {
      throw new GameException(
          ErrorCode.DEADLINE_PASSED, "Clock " + clock + " reached the deadline " + deadline);
    }
  }
}
