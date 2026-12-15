package com.hagglemaster.game.market;

import java.util.Map;
import java.util.UUID;

/**
 * Court session status per stall and item of a day, for {@code DayView.sessionStatus}. Declared
 * here and implemented by the courtroom, so the market shows it without depending on the courtroom
 * (ADR-16).
 */
public interface SessionStatuses {

  /** Keys are {@link #key(String, String)}; values are status names such as {@code PAUSED}. */
  Map<String, String> forDay(UUID dayId);

  static String key(String stallId, String itemId) {
    return stallId + "/" + itemId;
  }
}
