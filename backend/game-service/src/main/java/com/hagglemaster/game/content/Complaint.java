package com.hagglemaster.game.content;

import java.util.List;

/**
 * A complaint a player can raise against a seller ({@code content/complaints.yaml}). The text lives
 * under {@code complaints.<id>}.
 *
 * @param appliesTo item ids, or {@code "*"} for every item
 * @param requiresSkill shop skill id that unlocks the complaint, or null
 * @param validWhen all set conditions must hold for the complaint to be valid
 * @param dropPercent share of the market price the threshold drops by when valid, 1 to 15
 */
public record Complaint(
    String id,
    List<String> appliesTo,
    String requiresSkill,
    Conditions validWhen,
    int dropPercent) {

  public static final String ANY_ITEM = "*";

  public Complaint {
    appliesTo = ContentCollections.copy(appliesTo);
  }

  /**
   * Conditions of {@code validWhen}. An unset (null) condition is ignored; list values are OR-ed.
   * Unknown keys are rejected when the file is parsed.
   *
   * @param clockAtLeast {@code HH:MM}, inclusive
   * @param clockBefore {@code HH:MM}, exclusive
   */
  public record Conditions(
      List<Timeslot> timeslot,
      List<Weather> weather,
      List<StallLocation> stallLocation,
      List<StallFlag> stallFlagsAny,
      String clockAtLeast,
      String clockBefore,
      Boolean cheaperStallForSameItem) {

    public Conditions {
      timeslot = ContentCollections.copy(timeslot);
      weather = ContentCollections.copy(weather);
      stallLocation = ContentCollections.copy(stallLocation);
      stallFlagsAny = ContentCollections.copy(stallFlagsAny);
    }

    public boolean isEmpty() {
      return timeslot == null
          && weather == null
          && stallLocation == null
          && stallFlagsAny == null
          && clockAtLeast == null
          && clockBefore == null
          && cheaperStallForSameItem == null;
    }
  }
}
