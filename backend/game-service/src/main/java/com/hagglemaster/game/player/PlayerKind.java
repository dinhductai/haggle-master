package com.hagglemaster.game.player;

/** A guest plays without signing in; a user has a Keycloak account. */
public enum PlayerKind {
  GUEST,
  USER;

  static final String GUEST_SUBJECT_PREFIX = "guest:";

  /** Guest subjects are minted by the BFF as {@code "guest:<uuid>"} (docs/04-api.md). */
  public static PlayerKind ofSubject(String subject) {
    return subject.startsWith(GUEST_SUBJECT_PREFIX) ? GUEST : USER;
  }
}
