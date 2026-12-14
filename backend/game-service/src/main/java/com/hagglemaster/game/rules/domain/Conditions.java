package com.hagglemaster.game.rules.domain;

import com.hagglemaster.game.content.StallFlag;
import com.hagglemaster.game.content.StallLocation;
import com.hagglemaster.game.content.Timeslot;
import com.hagglemaster.game.content.Weather;
import com.hagglemaster.game.rules.EvaluationContext;
import com.hagglemaster.game.shared.GameClock;
import java.util.Set;

/** The seven condition types of docs/03-domain-rules.md section 6. List values are OR-ed. */
public final class Conditions {

  private Conditions() {}

  public record TimeslotIn(Set<Timeslot> allowed) implements Condition {
    public TimeslotIn {
      allowed = Set.copyOf(allowed);
    }

    @Override
    public boolean test(EvaluationContext context) {
      return allowed.contains(context.timeslot());
    }
  }

  public record WeatherIn(Set<Weather> allowed) implements Condition {
    public WeatherIn {
      allowed = Set.copyOf(allowed);
    }

    @Override
    public boolean test(EvaluationContext context) {
      return allowed.contains(context.weather());
    }
  }

  public record StallLocationIn(Set<StallLocation> allowed) implements Condition {
    public StallLocationIn {
      allowed = Set.copyOf(allowed);
    }

    @Override
    public boolean test(EvaluationContext context) {
      return allowed.contains(context.stallLocation());
    }
  }

  public record StallHasAnyFlag(Set<StallFlag> flags) implements Condition {
    public StallHasAnyFlag {
      flags = Set.copyOf(flags);
    }

    @Override
    public boolean test(EvaluationContext context) {
      return flags.stream().anyMatch(context.stallFlags()::contains);
    }
  }

  /** Inclusive: true from this minute on. */
  public record ClockAtLeast(GameClock time) implements Condition {
    @Override
    public boolean test(EvaluationContext context) {
      return context.clock().isAtOrAfter(time);
    }
  }

  /** Exclusive: false from this minute on. */
  public record ClockBefore(GameClock time) implements Condition {
    @Override
    public boolean test(EvaluationContext context) {
      return context.clock().isBefore(time);
    }
  }

  /** {@code true} needs a cheaper stall nearby; {@code false} needs none. */
  public record CheaperStallForSameItem(boolean expected) implements Condition {
    @Override
    public boolean test(EvaluationContext context) {
      return context.cheaperStallExists() == expected;
    }
  }
}
