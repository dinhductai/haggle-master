package com.hagglemaster.game.shared;

import java.util.Objects;

/**
 * A request the game refuses for a known reason. The web layer turns it into a problem+json
 * response carrying {@link #code()}. The message is for logs and developers, never shown to
 * players.
 */
public class GameException extends RuntimeException {

  private final ErrorCode code;

  public GameException(ErrorCode code, String message) {
    super(message);
    this.code = Objects.requireNonNull(code, "code");
  }

  public ErrorCode code() {
    return code;
  }
}
