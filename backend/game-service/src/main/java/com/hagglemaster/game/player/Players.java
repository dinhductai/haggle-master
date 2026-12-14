package com.hagglemaster.game.player;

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
}
