package com.hagglemaster.game.market.domain;

import com.hagglemaster.game.content.Timeslot;
import com.hagglemaster.game.shared.GameClock;

/**
 * Times of a shopping trip per timeslot (docs/03-domain-rules.md section 3, step 1).
 *
 * @param start when the player arrives at the market entrance
 * @param deadline when mom wants the player home
 * @param marketCloses when sellers pack up (afternoon only)
 */
public record DaySchedule(GameClock start, GameClock deadline, GameClock marketCloses) {

  private static final DaySchedule MORNING =
      new DaySchedule(GameClock.parse("06:30"), GameClock.parse("08:30"), null);
  private static final DaySchedule AFTERNOON =
      new DaySchedule(GameClock.parse("16:30"), GameClock.parse("18:30"), GameClock.parse("18:00"));

  public static DaySchedule of(Timeslot timeslot) {
    return switch (timeslot) {
      case MORNING -> MORNING;
      case AFTERNOON -> AFTERNOON;
    };
  }
}
