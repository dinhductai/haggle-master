package com.hagglemaster.game.courtroom.internal;

import com.hagglemaster.game.market.SessionStatuses;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Tells the market's DayView which stall items have a session and in what state. */
@Component
class CourtSessionStatuses implements SessionStatuses {

  private final CourtSessionRepository sessions;

  CourtSessionStatuses(CourtSessionRepository sessions) {
    this.sessions = sessions;
  }

  @Override
  public Map<String, String> forDay(UUID dayId) {
    return sessions.findByDayId(dayId).stream()
        .collect(
            Collectors.toMap(
                s -> SessionStatuses.key(s.stallId(), s.itemId()), s -> s.status().name()));
  }
}
