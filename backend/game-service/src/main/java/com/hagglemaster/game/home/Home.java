package com.hagglemaster.game.home;

import com.hagglemaster.game.shared.PlayerId;
import java.util.UUID;

/** Public API of the home module. */
public interface Home {

  /**
   * Ends the day and lets mom judge it. Calling it again returns the same result without paying the
   * savings twice.
   */
  DayResult goHome(PlayerId playerId, UUID dayId);
}
