package com.hagglemaster.game.courtroom;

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
 * The courtroom over HTTP with the fixture content: beef is always on the list and sold at
 * ba-tu-beef and ong-nam-meat.
 */
@SpringBootTest
@ActiveProfiles("dev-noauth")
@AutoConfigureMockMvc
@Testcontainers
class CourtroomIT {

  @Container @ServiceConnection
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7");

  private static final JsonMapper JSON = JsonMapper.builder().build();

  @Autowired private MockMvc mockMvc;
  @Autowired private JdbcClient jdbc;

  private String subject;
  private JsonNode day;

  @BeforeEach
  void startDay() throws Exception {
    subject = "guest:" + UUID.randomUUID();
    day = json(call(post("/api/days")).andExpect(status().isCreated()));
  }

  @Test
  void enteringOpensASessionAndWalksThePlayerThere() throws Exception {
    JsonNode session = json(enter("ba-tu-beef", "beef").andExpect(status().isOk()));

    assertThat(session.get("status").asString()).isEqualTo("OPEN");
    assertThat(session.get("dignity").asInt()).isEqualTo(2);
    assertThat(session.get("sellerId").asString()).isEqualTo("ba-tu");
    assertThat(session.get("currentAsk").asLong()).isEqualTo(askAt("ba-tu-beef", "beef"));
    // entrance x8 to ba-tu-beef x42 on the ground floor: 34 px = 1 minute, plus 1 to enter
    assertThat(session.get("clock").asInt()).isEqualTo(day.get("clock").asInt() + 2);
    assertThat(session.get("lastSellerLine").get("key").asString())
        .startsWith("seller.greet.BRASH.");
    assertThat(session.get("complaints").findValuesAsString("id"))
        .contains("meat-not-fresh")
        .doesNotContain("rigged-scale"); // needs SHARP_EYE

    JsonNode current = currentDay();
    assertThat(current.get("position").asString()).isEqualTo("ba-tu-beef");
    assertThat(stallItem(current, "ba-tu-beef", "beef").get("sessionStatus").asString())
        .isEqualTo("OPEN");
  }

  @Test
  void twoAbsurdOffersBanTheStallAndRaiseTheOtherBeefStall() throws Exception {
    long otherAsk = askAt("ong-nam-meat", "beef");
    String id = sessionId(enter("ba-tu-beef", "beef"));

    JsonNode first = json(offer(id, 1_000).andExpect(status().isOk()));
    assertThat(first.get("outcome").asString()).isEqualTo("OFFER_ABSURD");
    assertThat(first.get("reaction").get("catsLaugh").asBoolean()).isTrue();
    assertThat(first.get("reaction").get("judgeLine").get("key").asString())
        .isEqualTo("judge.absurd.0");
    assertThat(first.get("session").get("dignity").asInt()).isEqualTo(1);

    JsonNode second = json(offer(id, 1_000).andExpect(status().isOk()));
    assertThat(second.get("session").get("status").asString()).isEqualTo("BANNED");
    assertThat(second.get("reaction").get("judgeLine").get("key").asString())
        .isEqualTo("judge.banned.0");

    JsonNode current = currentDay();
    assertThat(stall(current, "ba-tu-beef").get("banned").asBoolean()).isTrue();
    assertThat(stallItem(current, "ong-nam-meat", "beef").get("askPrice").asLong())
        .isEqualTo(roundUp1000(otherAsk * 1.10));
    enter("ba-tu-beef", "beef")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("STALL_BANNED"));
  }

  @Test
  void acceptBuysTheItemAndCrossesItOff() throws Exception {
    String id = sessionId(enter("ba-tu-beef", "beef"));
    long ask = askAt("ba-tu-beef", "beef");

    JsonNode result = json(call(post("/api/court-sessions/" + id + "/accept")));

    assertThat(result.get("outcome").asString()).isEqualTo("ACCEPTED_ASK");
    assertThat(result.get("purchase").get("pricePaid").asLong()).isEqualTo(ask);
    assertThat(result.get("session").get("cashLeft").asLong())
        .isEqualTo(day.get("budget").asLong() - ask);
    JsonNode current = currentDay();
    JsonNode beef = current.get("shoppingList").get(0);
    assertThat(beef.get("itemId").asString()).isEqualTo("beef");
    assertThat(beef.get("purchase").get("stallId").asString()).isEqualTo("ba-tu-beef");
    enter("ong-nam-meat", "beef")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("ITEM_ALREADY_BOUGHT"));
  }

  @Test
  void leavingAndComingBackKeepsTheSession() throws Exception {
    String id = sessionId(enter("ba-tu-beef", "beef"));
    offer(id, 1_000);
    JsonNode leftDay = json(call(post("/api/court-sessions/" + id + "/leave")));
    assertThat(stallItem(leftDay, "ba-tu-beef", "beef").get("sessionStatus").asString())
        .isEqualTo("PAUSED");

    JsonNode back = json(enter("ba-tu-beef", "beef"));

    assertThat(back.get("sessionId").asString()).isEqualTo(id);
    assertThat(back.get("status").asString()).isEqualTo("OPEN");
    assertThat(back.get("dignity").asInt()).isEqualTo(1);
  }

  @Test
  void enteringAnotherStallPausesTheOpenSession() throws Exception {
    String beef = sessionId(enter("ba-tu-beef", "beef"));

    enter("co-hoa-fish", "carp").andExpect(status().isOk());

    JsonNode first = json(call(get("/api/court-sessions/" + beef)));
    assertThat(first.get("status").asString()).isEqualTo("PAUSED");
    offer(beef, 100_000)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("SESSION_NOT_OPEN"));
  }

  @Test
  void complaintsAreJudgedOnceAndOnlyWhenAvailable() throws Exception {
    String id = sessionId(enter("ba-tu-beef", "beef"));

    JsonNode first = json(complain(id, "dusty-roadside")); // ba-tu-beef is STREET_SIDE
    assertThat(first.get("outcome").asString()).isEqualTo("COMPLAINT_VALID");
    assertThat(first.get("session").get("currentAsk").asLong())
        .isLessThan(askAt("ba-tu-beef", "beef"));

    complain(id, "dusty-roadside")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("COMPLAINT_ALREADY_USED"));
    complain(id, "rigged-scale")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("COMPLAINT_NOT_AVAILABLE"));
  }

  @Test
  void offersMustBeWholeThousands() throws Exception {
    String id = sessionId(enter("ba-tu-beef", "beef"));

    offer(id, 1_500)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
  }

  @Test
  void pastTheDeadlineOnlyGoingHomeIsLeft() throws Exception {
    String id = sessionId(enter("ba-tu-beef", "beef"));
    jdbc.sql("UPDATE market.days SET clock = deadline WHERE id = :id")
        .param("id", UUID.fromString(day.get("dayId").asString()))
        .update();

    offer(id, 100_000)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("DEADLINE_PASSED"));
  }

  @Test
  void cannotPayMoreThanIsLeft() throws Exception {
    String id = sessionId(enter("ba-tu-beef", "beef"));
    jdbc.sql("UPDATE market.days SET cash_spent = budget - 1000 WHERE id = :id")
        .param("id", UUID.fromString(day.get("dayId").asString()))
        .update();

    call(post("/api/court-sessions/" + id + "/accept"))
        .andExpect(status().isPaymentRequired())
        .andExpect(jsonPath("$.code").value("INSUFFICIENT_CASH"));
  }

  @Test
  void anotherPlayersSessionDoesNotExist() throws Exception {
    String id = sessionId(enter("ba-tu-beef", "beef"));

    mockMvc
        .perform(
            get("/api/court-sessions/" + id).header("X-Dev-Subject", "guest:" + UUID.randomUUID()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("SESSION_NOT_FOUND"));
  }

  @Test
  void doubleClickedOfferIsJudgedOnce() throws Exception {
    String id = sessionId(enter("ba-tu-beef", "beef"));
    CountDownLatch start = new CountDownLatch(1);
    try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
      List<Future<Integer>> calls = new ArrayList<>();
      for (int i = 0; i < 2; i++) {
        calls.add(
            pool.submit(
                () -> {
                  start.await();
                  return offer(id, 1_000).andReturn().getResponse().getStatus();
                }));
      }
      start.countDown();
      List<Integer> statuses = new ArrayList<>();
      for (Future<Integer> call : calls) {
        statuses.add(call.get());
      }

      assertThat(statuses).containsExactlyInAnyOrder(200, 409);
    }
    assertThat(json(call(get("/api/court-sessions/" + id))).get("dignity").asInt()).isEqualTo(1);
  }

  @Test
  void responsesNeverCarrySecretPrices() throws Exception {
    String id = sessionId(enter("ba-tu-beef", "beef"));
    String body =
        offer(id, 1_000).andReturn().getResponse().getContentAsString()
            + call(get("/api/court-sessions/" + id)).andReturn().getResponse().getContentAsString();

    assertThat(body).doesNotContain("threshold", "\"cost\"", "marketPrice");
  }

  private ResultActions enter(String stallId, String itemId) throws Exception {
    return call(
        post("/api/days/" + day.get("dayId").asString() + "/stalls/" + stallId + "/enter")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"itemId\":\"" + itemId + "\"}"));
  }

  private ResultActions offer(String sessionId, long amount) throws Exception {
    return call(
        post("/api/court-sessions/" + sessionId + "/offers")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"amount\":" + amount + "}"));
  }

  private ResultActions complain(String sessionId, String complaintId) throws Exception {
    return call(
        post("/api/court-sessions/" + sessionId + "/complaints")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"complaintId\":\"" + complaintId + "\"}"));
  }

  private ResultActions call(MockHttpServletRequestBuilder request) throws Exception {
    return mockMvc.perform(request.header("X-Dev-Subject", subject));
  }

  private JsonNode currentDay() throws Exception {
    return json(call(get("/api/days/current")).andExpect(status().isOk()));
  }

  private long askAt(String stallId, String itemId) {
    return stallItem(day, stallId, itemId).get("askPrice").asLong();
  }

  private static JsonNode stall(JsonNode dayView, String stallId) {
    for (JsonNode stall : dayView.get("stalls")) {
      if (stall.get("stallId").asString().equals(stallId)) {
        return stall;
      }
    }
    throw new AssertionError("No stall " + stallId);
  }

  private static JsonNode stallItem(JsonNode dayView, String stallId, String itemId) {
    for (JsonNode item : stall(dayView, stallId).get("items")) {
      if (item.get("itemId").asString().equals(itemId)) {
        return item;
      }
    }
    throw new AssertionError("No " + itemId + " at " + stallId);
  }

  private static String sessionId(ResultActions result) throws Exception {
    return json(result).get("sessionId").asString();
  }

  private static long roundUp1000(double vnd) {
    return (long) Math.ceil(vnd / 1000 - 1e-9) * 1000;
  }

  private static JsonNode json(ResultActions result) {
    try {
      return JSON.readTree(result.andReturn().getResponse().getContentAsString());
    } catch (Exception e) {
      throw new AssertionError(e);
    }
  }
}
