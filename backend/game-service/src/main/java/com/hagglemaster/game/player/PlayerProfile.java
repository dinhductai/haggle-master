package com.hagglemaster.game.player;

import com.hagglemaster.game.shared.Money;
import com.hagglemaster.game.shared.PlayerId;
import java.util.List;
import java.util.UUID;

/**
 * What a player owns and has achieved. {@code displayName} is null for guests, who are shown as
 * "Guest {@code guestTag}"; users have no guest tag.
 */
public record PlayerProfile(
    PlayerId id,
    PlayerKind kind,
    String displayName,
    Integer guestTag,
    Money piggyBalance,
    List<String> skills,
    Stats stats) {

  private static final int GUEST_TAG_MIN = 1000;
  private static final int GUEST_TAG_SPAN = 9000;

  public PlayerProfile {
    skills = List.copyOf(skills);
  }

  public record Stats(int daysPlayed, int courtWins, int punishments, Money bestSavings) {}

  /** Four digits derived from the id, so it is stable without being stored. */
  public static int guestTagOf(UUID id) {
    return GUEST_TAG_MIN
        + (int)
            Math.floorMod(
                id.getMostSignificantBits() ^ id.getLeastSignificantBits(), (long) GUEST_TAG_SPAN);
  }
}
