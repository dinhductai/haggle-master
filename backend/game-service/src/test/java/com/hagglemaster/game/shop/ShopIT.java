package com.hagglemaster.game.shop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The piggy-bank shop over HTTP with the fixture shop (SWEET_TALK 30k, SHARP_EYE 40k, CHIPS 5k).
 */
@SpringBootTest
@ActiveProfiles("dev-noauth")
@AutoConfigureMockMvc
@Testcontainers
class ShopIT {

  @Container @ServiceConnection
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7");

  private static final JsonMapper JSON = JsonMapper.builder().build();

  @Autowired private MockMvc mockMvc;
  @Autowired private JdbcClient jdbc;

  private String subject;
  private UUID playerId;

  @BeforeEach
  void newPlayer() throws Exception {
    subject = "guest:" + UUID.randomUUID();
    playerId = UUID.fromString(json(call(get("/api/me"))).get("playerId").asString());
  }

  @Test
  void listsEveryItemWithPriceAndOwnership() throws Exception {
    setPiggy(30_000);
    buy("SWEET_TALK").andExpect(status().isOk());

    JsonNode items = json(call(get("/api/shop/items")).andExpect(status().isOk()));

    assertThat(items.findValuesAsString("itemId"))
        .containsExactly("SWEET_TALK", "SHARP_EYE", "CHIPS");
    assertThat(items.get(0).get("kind").asString()).isEqualTo("SKILL");
    assertThat(items.get(0).get("price").asLong()).isEqualTo(30_000);
    assertThat(items.get(0).get("owned").asBoolean()).isTrue();
    assertThat(items.get(1).get("owned").asBoolean()).isFalse();
  }

  @Test
  void buyingASkillPaysAndAddsIt() throws Exception {
    setPiggy(45_000);

    JsonNode player = json(buy("SWEET_TALK").andExpect(status().isOk()));

    assertThat(player.get("piggyBalance").asLong()).isEqualTo(15_000);
    assertThat(player.get("skills").get(0).asString()).isEqualTo("SWEET_TALK");
    assertThat(json(call(get("/api/me"))).get("piggyBalance").asLong()).isEqualTo(15_000);
  }

  @Test
  void notEnoughInThePiggyBankIsRefused() throws Exception {
    setPiggy(39_000);

    buy("SHARP_EYE")
        .andExpect(status().isPaymentRequired())
        .andExpect(jsonPath("$.code").value("INSUFFICIENT_PIGGY"));
    assertThat(json(call(get("/api/me"))).get("piggyBalance").asLong()).isEqualTo(39_000);
  }

  @Test
  void anOwnedSkillIsRefused() throws Exception {
    setPiggy(100_000);
    buy("SWEET_TALK");

    buy("SWEET_TALK")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("SKILL_ALREADY_OWNED"));
    assertThat(json(call(get("/api/me"))).get("piggyBalance").asLong()).isEqualTo(70_000);
  }

  @Test
  void snacksCanBeBoughtRepeatedly() throws Exception {
    setPiggy(10_000);

    buy("CHIPS").andExpect(status().isOk());
    JsonNode player = json(buy("CHIPS").andExpect(status().isOk()));

    assertThat(player.get("piggyBalance").asLong()).isZero();
    assertThat(player.get("skills")).isEmpty();
    Integer snacks =
        jdbc.sql("SELECT snacks_bought FROM player.player_stats WHERE player_id = :id")
            .param("id", playerId)
            .query(Integer.class)
            .single();
    assertThat(snacks).isEqualTo(2);
  }

  @Test
  void unknownItemIsAValidationError() throws Exception {
    buy("TIME_MACHINE")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
  }

  @Test
  void aDoubleClickedPurchasePaysOnce() throws Exception {
    setPiggy(60_000);
    CountDownLatch start = new CountDownLatch(1);
    List<Integer> statuses = new ArrayList<>();
    try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
      List<Future<Integer>> calls = new ArrayList<>();
      for (int i = 0; i < 2; i++) {
        calls.add(
            pool.submit(
                () -> {
                  start.await();
                  return buy("SWEET_TALK").andReturn().getResponse().getStatus();
                }));
      }
      start.countDown();
      for (Future<Integer> call : calls) {
        statuses.add(call.get());
      }
    }

    assertThat(statuses).containsExactlyInAnyOrder(200, 409);
    assertThat(json(call(get("/api/me"))).get("piggyBalance").asLong()).isEqualTo(30_000);
  }

  private void setPiggy(long vnd) {
    jdbc.sql("UPDATE player.players SET piggy_balance = :vnd WHERE id = :id")
        .param("vnd", vnd)
        .param("id", playerId)
        .update();
  }

  private ResultActions buy(String itemId) throws Exception {
    return call(
        post("/api/shop/purchases")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"itemId\":\"" + itemId + "\"}"));
  }

  private ResultActions call(MockHttpServletRequestBuilder request) throws Exception {
    return mockMvc.perform(request.header("X-Dev-Subject", subject));
  }

  private static JsonNode json(ResultActions result) {
    try {
      return JSON.readTree(result.andReturn().getResponse().getContentAsString());
    } catch (Exception e) {
      throw new AssertionError(e);
    }
  }
}
