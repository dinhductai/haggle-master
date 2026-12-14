package com.hagglemaster.game.web;

import java.util.Objects;

/**
 * Who is calling: the {@code sub} the identity layer vouches for ({@code "guest:<uuid>"} or a
 * Keycloak subject). Declare it as a controller parameter; a request without a trusted subject is
 * refused with 401 {@code UNAUTHENTICATED} before the controller runs.
 */
public record PlayerSubject(String value) {

  /** Matches {@code player.players.subject varchar(200)} in docs/05-data-model.md. */
  public static final int MAX_LENGTH = 200;

  public PlayerSubject {
    Objects.requireNonNull(value, "value");
    if (value.isBlank() || value.length() > MAX_LENGTH) {
      throw new IllegalArgumentException("Subject must be 1.." + MAX_LENGTH + " characters");
    }
  }
}
