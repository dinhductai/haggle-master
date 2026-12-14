package com.hagglemaster.game.rules;

import com.hagglemaster.game.content.StallFlag;
import com.hagglemaster.game.content.StallLocation;
import com.hagglemaster.game.content.Timeslot;
import com.hagglemaster.game.content.Weather;
import com.hagglemaster.game.shared.GameClock;
import java.util.Set;

/** A neutral morning at an indoor stall; tests change one fact at a time. */
public record Contexts(
    Timeslot timeslot,
    Weather weather,
    String clock,
    StallLocation location,
    Set<StallFlag> flags,
    boolean cheaperStall) {

  public static Contexts neutral() {
    return new Contexts(
        Timeslot.MORNING, Weather.SUNNY, "08:00", StallLocation.INDOOR, Set.of(), false);
  }

  public Contexts at(Timeslot t, String hhmm) {
    return new Contexts(t, weather, hhmm, location, flags, cheaperStall);
  }

  public Contexts weather(Weather w) {
    return new Contexts(timeslot, w, clock, location, flags, cheaperStall);
  }

  public Contexts location(StallLocation l) {
    return new Contexts(timeslot, weather, clock, l, flags, cheaperStall);
  }

  public Contexts withFlags(StallFlag... f) {
    return new Contexts(timeslot, weather, clock, location, Set.of(f), cheaperStall);
  }

  public Contexts cheaperStall(boolean c) {
    return new Contexts(timeslot, weather, clock, location, flags, c);
  }

  public EvaluationContext build() {
    return new EvaluationContext(
        timeslot, weather, GameClock.parse(clock), location, flags, cheaperStall);
  }
}
