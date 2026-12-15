package com.hagglemaster.game.courtroom.domain;

/** What a courtroom action led to (docs/04-api.md, {@code CourtActionResult.outcome}). */
public enum Outcome {
  OFFER_ABSURD,
  OFFER_COUNTERED,
  OFFER_FINAL,
  OFFER_ACCEPTED,
  COMPLAINT_VALID,
  COMPLAINT_INVALID,
  ACCEPTED_ASK;

  /** The cats laugh and the player loses a heart of dignity. */
  public boolean isHumiliating() {
    return this == OFFER_ABSURD || this == COMPLAINT_INVALID;
  }
}
