package com.hagglemaster.game.rules.domain;

import com.hagglemaster.game.content.Complaint;
import com.hagglemaster.game.shared.GameClock;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * Turns a complaint's {@code validWhen} into conditions, one registration per key. Adding a
 * condition type means a field in {@link Complaint.Conditions} (so the YAML key is accepted), a
 * class in {@link Conditions} and one line here. Unknown keys never reach this class: the content
 * loader rejects them.
 */
public final class ConditionRegistry {

  private static final List<Function<Complaint.Conditions, Condition>> REGISTRATIONS =
      List.of(
          c -> c.timeslot() == null ? null : new Conditions.TimeslotIn(Set.copyOf(c.timeslot())),
          c -> c.weather() == null ? null : new Conditions.WeatherIn(Set.copyOf(c.weather())),
          c ->
              c.stallLocation() == null
                  ? null
                  : new Conditions.StallLocationIn(Set.copyOf(c.stallLocation())),
          c ->
              c.stallFlagsAny() == null
                  ? null
                  : new Conditions.StallHasAnyFlag(Set.copyOf(c.stallFlagsAny())),
          c ->
              c.clockAtLeast() == null
                  ? null
                  : new Conditions.ClockAtLeast(GameClock.parse(c.clockAtLeast())),
          c ->
              c.clockBefore() == null
                  ? null
                  : new Conditions.ClockBefore(GameClock.parse(c.clockBefore())),
          c ->
              c.cheaperStallForSameItem() == null
                  ? null
                  : new Conditions.CheaperStallForSameItem(c.cheaperStallForSameItem()));

  private ConditionRegistry() {}

  /** The conditions that are set; an empty {@code validWhen} gives an empty list (always true). */
  public static List<Condition> compile(Complaint.Conditions validWhen) {
    List<Condition> conditions = new ArrayList<>();
    if (validWhen != null) {
      for (Function<Complaint.Conditions, Condition> registration : REGISTRATIONS) {
        Condition condition = registration.apply(validWhen);
        if (condition != null) {
          conditions.add(condition);
        }
      }
    }
    return List.copyOf(conditions);
  }
}
