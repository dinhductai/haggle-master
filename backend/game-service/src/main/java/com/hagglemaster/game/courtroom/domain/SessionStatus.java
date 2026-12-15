package com.hagglemaster.game.courtroom.domain;

/** Lifecycle of a court session (docs/03-domain-rules.md section 5). */
public enum SessionStatus {
  OPEN,
  PAUSED,
  BOUGHT,
  BANNED;

  public boolean isFinal() {
    return this == BOUGHT || this == BANNED;
  }
}
