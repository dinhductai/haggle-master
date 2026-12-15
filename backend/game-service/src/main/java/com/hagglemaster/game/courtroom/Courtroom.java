package com.hagglemaster.game.courtroom;

import com.hagglemaster.game.market.DaySnapshot;
import com.hagglemaster.game.web.CurrentPlayer;
import java.util.UUID;

/** Public API of the courtroom module: one method per courtroom endpoint. */
public interface Courtroom {

  CourtState enter(CurrentPlayer player, UUID dayId, String stallId, String itemId);

  CourtState get(CurrentPlayer player, UUID sessionId);

  CourtState offer(CurrentPlayer player, UUID sessionId, long amount);

  CourtState complain(CurrentPlayer player, UUID sessionId, String complaintId);

  CourtState accept(CurrentPlayer player, UUID sessionId);

  /** Pause the session and return to the market. */
  DaySnapshot leave(CurrentPlayer player, UUID sessionId);
}
