package com.hagglemaster.game.courtroom;

import com.hagglemaster.game.courtroom.domain.CourtSession;
import com.hagglemaster.game.courtroom.domain.Outcome;
import com.hagglemaster.game.courtroom.domain.Reaction;
import com.hagglemaster.game.market.DaySnapshot;
import com.hagglemaster.game.market.MarketEvent;
import com.hagglemaster.game.shared.LineRef;
import java.util.List;

/**
 * A session after a request, with the day as it now is. Includes the server-only threshold inside
 * {@link CourtSession}; web views must leave it out.
 *
 * @param outcome null for enter and read
 * @param reaction null for enter and read
 */
public record CourtState(
    CourtSession session,
    DaySnapshot day,
    String sellerId,
    List<ComplaintOption> complaints,
    LineRef lastSellerLine,
    Outcome outcome,
    Reaction reaction,
    List<MarketEvent> events) {

  public CourtState {
    complaints = List.copyOf(complaints);
    events = List.copyOf(events);
  }

  public record ComplaintOption(String id, boolean used) {}
}
