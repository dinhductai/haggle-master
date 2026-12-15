package com.hagglemaster.game;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class SecretScanTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  @Test
  void findsASecretDeepInsideArrays() {
    var json = JSON.readTree("{\"stalls\":[{\"items\":[{\"askPrice\":1,\"threshold\":2}]}]}");

    assertThatThrownBy(() -> SecretScan.assertNoSecrets(json))
        .hasMessageContaining("$.stalls[0].items[0].threshold");
  }

  @Test
  void valuesThatOnlyMentionASecretAreFine() {
    var json = JSON.readTree("{\"note\":\"threshold\",\"costume\":3}");

    assertThatCode(() -> SecretScan.assertNoSecrets(json)).doesNotThrowAnyException();
  }
}
