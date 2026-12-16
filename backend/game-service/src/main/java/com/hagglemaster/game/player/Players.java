package com.hagglemaster.game.player;

import com.hagglemaster.game.shared.Money;
import com.hagglemaster.game.shared.PlayerId;
import com.hagglemaster.game.web.PlayerSubject;

/** Public API of the player module. */
public interface Players {

  /**
   * The player behind a subject, created on first sight. Safe when two requests of a new subject
   * arrive at once: both get the same player.
   */
  PlayerId register(PlayerSubject subject);

  PlayerProfile profile(PlayerId id);

  /**
   * Adds a finished day to the player's stats and savings to the piggy bank, inside the caller's
   * transaction.
   *
   * @return the piggy balance afterwards
   */
  Money recordDay(PlayerId id, DayRecord day);

  /**
   * Pays for a shop item from the piggy bank: a skill is added, a snack counted. The caller checks
   * the shop rules first; this only refuses what would break the data. Joins the caller's
   * transaction, and a concurrent change to the same player fails with an optimistic lock error.
   *
   * @return the profile afterwards
   */
  PlayerProfile purchase(PlayerId id, Purchase purchase);

  /**
   * Moves a guest's piggy bank, skills and stats into a user's account when the guest signs in
   * (docs/04-api.md section 6). Piggy balances and counters add up, skills are united keeping the
   * earlier purchase, the best savings is the larger one. The guest keeps its rows, marked as
   * merged, with an empty piggy bank. Calling again with the same pair changes nothing; two calls
   * at once merge once.
   *
   * @throws com.hagglemaster.game.shared.GameException {@code GUEST_ALREADY_MERGED} when the guest
   *     went into another account, {@code VALIDATION_ERROR} when the subjects are not a guest and a
   *     user
   */
  MergeOutcome mergeGuest(PlayerSubject guest, PlayerSubject user);

  enum MergeOutcome {
    MERGED,
    /** The guest was merged into this user before. */
    ALREADY_MERGED,
    /** The guest never played, so there is nothing to move. */
    NO_GUEST
  }

  /**
   * @param skill true for a skill, false for a snack
   */
  record Purchase(String itemId, Money price, boolean skill) {}

  /**
   * @param courtWins items bought below the market price that day
   */
  record DayRecord(boolean punished, Money savings, int courtWins) {}
}
