package com.hagglemaster.game.shared;

/**
 * Error codes of the public API (docs/04-api.md section 7). The client maps a code to text in its
 * own language; the HTTP status is fixed per code. Kept free of Spring so domain code can throw
 * {@link GameException} without depending on the web layer.
 */
public enum ErrorCode {
  VALIDATION_ERROR(400),
  UNAUTHENTICATED(401),
  /** A trusted caller that may not use this endpoint, such as a player calling /internal. */
  FORBIDDEN(403),
  INSUFFICIENT_CASH(402),
  INSUFFICIENT_PIGGY(402),
  DAY_NOT_FOUND(404),
  SESSION_NOT_FOUND(404),
  STALL_NOT_FOUND(404),
  SESSION_NOT_OPEN(409),
  STALL_BANNED(409),
  ITEM_ALREADY_BOUGHT(409),
  ITEM_NOT_ON_LIST(409),
  COMPLAINT_NOT_AVAILABLE(409),
  COMPLAINT_ALREADY_USED(409),
  DEADLINE_PASSED(409),
  SKILL_ALREADY_OWNED(409),
  CONCURRENT_MODIFICATION(409),
  /** The guest was already merged into a different account. */
  GUEST_ALREADY_MERGED(409),
  RATE_LIMITED(429),
  /**
   * A request the API does not support at all (unknown path, wrong method or media type). Raised by
   * the framework, never by game logic; the response keeps the framework's status.
   */
  UNSUPPORTED_REQUEST(404),
  INTERNAL_ERROR(500);

  private final int httpStatus;

  ErrorCode(int httpStatus) {
    this.httpStatus = httpStatus;
  }

  public int httpStatus() {
    return httpStatus;
  }
}
