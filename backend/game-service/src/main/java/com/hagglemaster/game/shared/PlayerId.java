package com.hagglemaster.game.shared;

import java.util.Objects;
import java.util.UUID;

/** Identity of a player across modules (player.players.id in docs/05-data-model.md). */
public record PlayerId(UUID value) {

  public PlayerId {
    Objects.requireNonNull(value, "value");
  }

  public static PlayerId of(UUID value) {
    return new PlayerId(value);
  }

  public static PlayerId newId() {
    return new PlayerId(UUID.randomUUID());
  }

  @Override
  public String toString() {
    return value.toString();
  }
}
