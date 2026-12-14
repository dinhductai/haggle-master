package com.hagglemaster.game.player;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class PlayerProfileTest {

  @Test
  void guestTagIsFourDigitsAndStable() {
    IntStream.range(0, 1_000)
        .mapToObj(i -> UUID.randomUUID())
        .forEach(
            id -> {
              assertThat(PlayerProfile.guestTagOf(id)).isBetween(1000, 9999);
              assertThat(PlayerProfile.guestTagOf(id)).isEqualTo(PlayerProfile.guestTagOf(id));
            });
  }

  @Test
  void kindFollowsTheSubjectPrefix() {
    assertThat(PlayerKind.ofSubject("guest:6f1c")).isEqualTo(PlayerKind.GUEST);
    assertThat(PlayerKind.ofSubject("2b0e-keycloak-sub")).isEqualTo(PlayerKind.USER);
    assertThat(PlayerKind.ofSubject("Guest:6f1c")).isEqualTo(PlayerKind.USER);
  }
}
