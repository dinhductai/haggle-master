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
   * @param courtWins items bought below the market price that day
   */
  record DayRecord(boolean punished, Money savings, int courtWins) {}
}
