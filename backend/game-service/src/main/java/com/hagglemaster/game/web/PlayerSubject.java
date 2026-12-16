package com.hagglemaster.game.web;

import java.util.Objects;

/**
 * Who is calling: the {@code sub} the identity layer vouches for ({@code "guest:<uuid>"} or a
 * Keycloak subject). Declare it as a controller parameter; a request without a trusted subject is
 * refused with 401 {@code UNAUTHENTICATED} before the controller runs.
 *
 * @param displayName the name a signed-in user chose in Keycloak, cut to {@link #MAX_DISPLAY_NAME}
 *     characters; null for guests and for the dev header
 */
public record PlayerSubject(String value, String displayName) {

  /** Matches {@code player.players.subject varchar(200)} in docs/05-data-model.md. */
  public static final int MAX_LENGTH = 200;

  /** Matches {@code player.players.display_name varchar(60)}. */
  public static final int MAX_DISPLAY_NAME = 60;

  public PlayerSubject {
    Objects.requireNonNull(value, "value");
    if (value.isBlank() || value.length() > MAX_LENGTH) {
      throw new IllegalArgumentException("Subject must be 1.." + MAX_LENGTH + " characters");
    }
    displayName = cut(displayName);
  }

  public PlayerSubject(String value) {
    this(value, null);
  }

  private static String cut(String name) {
    if (name == null || name.isBlank()) {
      return null;
    }
    String trimmed = name.strip();
    if (trimmed.codePointCount(0, trimmed.length()) <= MAX_DISPLAY_NAME) {
      return trimmed;
    }
    return trimmed.substring(0, trimmed.offsetByCodePoints(0, MAX_DISPLAY_NAME));
  }
}
