package com.hagglemaster.game.home;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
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

/** Going home over HTTP with the fixture content (home walk 10 minutes). */
@SpringBootTest
@ActiveProfiles("dev-noauth")
@AutoConfigureMockMvc
@Testcontainers
class HomeIT {

  @Container @ServiceConnection
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7");

  private static final JsonMapper JSON = JsonMapper.builder().build();
  private static final int HOME_WALK = 10;

  @Autowired private MockMvc mockMvc;
  @Autowired private JdbcClient jdbc;

  private String subject;
  private JsonNode day;
  private UUID dayId;

  @BeforeEach
  void startDay() throws Exception {
    subject = "guest:" + UUID.randomUUID();
    day = json(call(post("/api/days")).andExpect(status().isCreated()));
    dayId = UUID.fromString(day.get("dayId").asString());
  }

  @Test
  void goingHomeEmptyHandedIsPunished() throws Exception {
    JsonNode result = json(goHome().andExpect(status().isOk()));

    assertThat(result.get("verdict").asString()).isEqualTo("PUNISHED");
    assertThat(result.get("reasons").get(0).asString()).isEqualTo("MISSING_ITEM");
    assertThat(result.get("outcome").asString()).isIn("BROOM_CHASE", "DISHES_THREE_DAYS");
    assertThat(result.get("momLine").get("key").asString()).isEqualTo("mom.missingItem.0");
    assertThat(result.get("savings").asLong()).isZero();
    assertThat(result.get("changeToMom").asLong()).isEqualTo(day.get("budget").asLong());
    assertThat(result.get("arrival").asInt()).isEqualTo(day.get("clock").asInt() + HOME_WALK);
    assertThat(result.get("items").get(0).get("purchased").asBoolean()).isFalse();
    assertThat(result.get("items").get(0).get("marketPrice").asLong()).isPositive();
    assertThat(result.get("piggyBalance").asLong()).isZero();

    JsonNode me = json(call(get("/api/me")));
    assertThat(me.get("stats").get("daysPlayed").asInt()).isEqualTo(1);
    assertThat(me.get("stats").get("punishments").asInt()).isEqualTo(1);
    call(get("/api/days/current")).andExpect(status().isNotFound());
    JsonNode next = json(call(post("/api/days")).andExpect(status().isCreated()));
    assertThat(next.get("number").asInt()).isEqualTo(2);
  }

  @Test
  void buyingEverythingBelowTheMarketFillsThePiggyBank() throws Exception {
    int items = buyEverythingAtMarketMinus(2_000);

    JsonNode result = json(goHome());

    assertThat(result.get("verdict").asString()).isEqualTo("PRAISED");
    assertThat(result.get("outcome").asString()).isEqualTo("GOOD_JOB");
    assertThat(result.get("momLine").get("key").asString()).startsWith("mom.praised.");
    assertThat(result.get("savings").asLong()).isEqualTo(items * 2_000L);
    assertThat(result.get("totalMarket").asLong() - result.get("totalPaid").asLong())
        .isEqualTo(items * 2_000L);
    assertThat(result.get("changeToMom").asLong())
        .isEqualTo(day.get("budget").asLong() - result.get("totalMarket").asLong());
    assertThat(result.get("piggyBalance").asLong()).isEqualTo(items * 2_000L);

    JsonNode me = json(call(get("/api/me")));
    assertThat(me.get("piggyBalance").asLong()).isEqualTo(items * 2_000L);
    assertThat(me.get("stats").get("courtWins").asInt()).isEqualTo(items);
    assertThat(me.get("stats").get("bestSavings").asLong()).isEqualTo(items * 2_000L);
    assertThat(me.get("stats").get("punishments").asInt()).isZero();
  }

  @Test
  void goingHomeTwiceGivesTheSameResultAndPaysOnce() throws Exception {
    buyEverythingAtMarketMinus(1_000);
    String first = goHome().andReturn().getResponse().getContentAsString();

    String second =
        goHome().andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

    assertThat(second).isEqualTo(first);
    JsonNode me = json(call(get("/api/me")));
    assertThat(me.get("stats").get("daysPlayed").asInt()).isEqualTo(1);
    assertThat(me.get("piggyBalance").asLong())
        .isEqualTo(JSON.readTree(first).get("savings").asLong());
  }

  @Test
  void pastTheDeadlineMomMakesYouFaceTheWall() throws Exception {
    buyEverythingAtMarketMinus(1_000);
    jdbc.sql("UPDATE market.days SET clock = deadline WHERE id = :id").param("id", dayId).update();

    JsonNode result = json(goHome());

    assertThat(result.get("late").asBoolean()).isTrue();
    assertThat(result.get("reasons").get(0).asString()).isEqualTo("LATE");
    assertThat(result.get("outcome").asString()).isEqualTo("FACE_THE_WALL");
    assertThat(result.get("savings").asLong()).isZero();
  }

  @Test
  void theDayIsOverOnceHome() throws Exception {
    goHome();

    call(post("/api/days/" + dayId + "/stalls/ba-tu-beef/enter")
            .contentType("application/json")
            .content("{\"itemId\":\"beef\"}"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("DAY_NOT_FOUND"));
  }

  @Test
  void anotherPlayersDayDoesNotExist() throws Exception {
    mockMvc
        .perform(
            post("/api/days/" + dayId + "/go-home")
                .header("X-Dev-Subject", "guest:" + UUID.randomUUID()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("DAY_NOT_FOUND"));
  }

  @Test
  void theResultNeverCarriesSecretPrices() throws Exception {
    String body = goHome().andReturn().getResponse().getContentAsString();

    assertThat(body).doesNotContain("threshold", "\"cost\"", "seed");
  }

  /** Marks every item bought at its market price minus a discount; returns how many. */
  private int buyEverythingAtMarketMinus(long discount) {
    int items =
        jdbc.sql(
                """
                UPDATE market.shopping_items s
                SET price_paid = o.market_price - :discount, purchased_stall_id = o.stall_id
                FROM (SELECT DISTINCT ON (item_id) item_id, stall_id, market_price
                      FROM market.stall_offers WHERE day_id = :day ORDER BY item_id, stall_id) o
                WHERE s.day_id = :day AND s.item_id = o.item_id
                """)
            .param("discount", discount)
            .param("day", dayId)
            .update();
    jdbc.sql(
            """
            UPDATE market.days SET cash_spent =
              (SELECT sum(price_paid) FROM market.shopping_items WHERE day_id = :day)
            WHERE id = :day
            """)
        .param("day", dayId)
        .update();
    return items;
  }

  private ResultActions goHome() throws Exception {
    return call(post("/api/days/" + dayId + "/go-home"));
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
