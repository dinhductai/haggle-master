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
   * @param skill true for a skill, false for a snack
   */
  record Purchase(String itemId, Money price, boolean skill) {}

  /**
   * @param courtWins items bought below the market price that day
   */
  record DayRecord(boolean punished, Money savings, int courtWins) {}
}
