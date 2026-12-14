package com.hagglemaster.game.rules;

import com.hagglemaster.game.content.StallFlag;
import com.hagglemaster.game.content.StallLocation;
import com.hagglemaster.game.content.Timeslot;
import com.hagglemaster.game.content.Weather;
import com.hagglemaster.game.shared.GameClock;
import java.util.Objects;
import java.util.Set;

/**
 * Facts a complaint is judged against, gathered by the caller (courtroom) from the day and the
 * stall. The rules module knows nothing about where they come from.
 *
 * @param cheaperStallExists another stall, not banned, sells the same item with a lower current ask
 */
public record EvaluationContext(
    Timeslot timeslot,
    Weather weather,
    GameClock clock,
    StallLocation stallLocation,
    Set<StallFlag> stallFlags,
    boolean cheaperStallExists) {

  public EvaluationContext {
    Objects.requireNonNull(timeslot, "timeslot");
    Objects.requireNonNull(weather, "weather");
    Objects.requireNonNull(clock, "clock");
    Objects.requireNonNull(stallLocation, "stallLocation");
    stallFlags = Set.copyOf(stallFlags);
  }
}
