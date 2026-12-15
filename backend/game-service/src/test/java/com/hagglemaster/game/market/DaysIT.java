package com.hagglemaster.game.market;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hagglemaster.game.market.domain.DayGenerator;
import com.hagglemaster.game.market.domain.GeneratedDay;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@ActiveProfiles("dev-noauth")
@AutoConfigureMockMvc
@Testcontainers
class DaysIT {

  @Container @ServiceConnection
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7");

  private static final JsonMapper JSON = JsonMapper.builder().build();

  @Autowired private MockMvc mockMvc;
  @Autowired private JdbcClient jdbc;
  @Autowired private DayGenerator generator;

  @Test
  void startCreatesADayAndStartingAgainReturnsIt() throws Exception {
    String subject = guest();

    JsonNode created = json(post(subject).andExpect(status().isCreated()));
    JsonNode again = json(post(subject).andExpect(status().isOk()));
    JsonNode current =
        json(
            mockMvc
                .perform(get("/api/days/current").header("X-Dev-Subject", subject))
                .andExpect(status().isOk()));

    assertThat(again).isEqualTo(created);
    assertThat(current).isEqualTo(created);
    assertThat(created.get("number").asInt()).isEqualTo(1);
    assertThat(created.get("status").asString()).isEqualTo("SHOPPING");
    assertThat(created.get("position").asString()).isEqualTo("entrance");
    assertThat(created.get("cashLeft")).isEqualTo(created.get("budget"));
    assertThat(created.get("shoppingList")).hasSize(3);
    assertThat(created.get("stalls")).hasSize(3);
  }

  @Test
  void viewMatchesTheDayGeneratedFromTheStoredSeed() throws Exception {
    JsonNode view = json(post(guest()).andExpect(status().isCreated()));
    long seed =
        jdbc.sql("SELECT seed FROM market.days WHERE id = :id")
            .param("id", UUID.fromString(view.get("dayId").asString()))
            .query(Long.class)
            .single();
    GeneratedDay expected = generator.generate(seed);

    assertThat(view.get("budget").asLong()).isEqualTo(expected.budget().vnd());
    assertThat(view.get("timeslot").asString()).isEqualTo(expected.timeslot().name());
    assertThat(view.get("clock").asInt()).isEqualTo(expected.schedule().start().minutes());
    assertThat(view.get("deadline").asInt()).isEqualTo(expected.schedule().deadline().minutes());
    for (JsonNode stall : view.get("stalls")) {
      GeneratedDay.DayStall generated =
          expected.stalls().stream()
              .filter(s -> s.stallId().equals(stall.get("stallId").asString()))
              .findFirst()
              .orElseThrow();
      for (JsonNode item : stall.get("items")) {
        assertThat(item.get("askPrice").asLong())
            .isEqualTo(generated.offers().get(item.get("itemId").asString()).initialAsk().vnd());
      }
      assertThat(stall.get("callout").get("key").asString())
          .startsWith("seller.callout." + generated.personality() + ".");
    }
  }

  @Test
  void responseNeverCarriesSecretPrices() throws Exception {
    String body =
        post(guest())
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();

    assertThat(body).doesNotContain("threshold", "\"cost\"", "marketPrice", "seed");
  }

  @Test
  void noCurrentDayIsDayNotFound() throws Exception {
    mockMvc
        .perform(get("/api/days/current").header("X-Dev-Subject", guest()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("DAY_NOT_FOUND"));
  }

  @Test
  void nextDayGetsTheNextNumber() throws Exception {
    String subject = guest();
    JsonNode first = json(post(subject).andExpect(status().isCreated()));
    jdbc.sql("UPDATE market.days SET status = 'FINISHED' WHERE id = :id")
        .param("id", UUID.fromString(first.get("dayId").asString()))
        .update();

    JsonNode second = json(post(subject).andExpect(status().isCreated()));

    assertThat(second.get("number").asInt()).isEqualTo(2);
    assertThat(second.get("dayId")).isNotEqualTo(first.get("dayId"));
  }

  @Test
  void concurrentStartsShareOneDay() throws Exception {
    String subject = guest();
    post(subject).andReturn(); // the player exists; only the day races
    jdbc.sql(
            "UPDATE market.days SET status = 'FINISHED' WHERE player_id ="
                + " (SELECT id FROM player.players WHERE subject = :s)")
        .param("s", subject)
        .update();
    int threads = 6;
    CountDownLatch start = new CountDownLatch(1);
    Callable<String> startDay =
        () -> {
          start.await();
          return json(post(subject)).get("dayId").asString();
        };
    List<String> dayIds;
    try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
      List<Future<String>> futures =
          IntStream.range(0, threads).mapToObj(i -> pool.submit(startDay)).toList();
      start.countDown();
      dayIds = futures.stream().map(DaysIT::join).toList();
    }

    assertThat(dayIds).containsOnly(dayIds.getFirst());
    long shopping =
        jdbc.sql(
                "SELECT count(*) FROM market.days WHERE status = 'SHOPPING' AND player_id ="
                    + " (SELECT id FROM player.players WHERE subject = :s)")
            .param("s", subject)
            .query(Long.class)
            .single();
    assertThat(shopping).isOne();
  }

  private ResultActions post(String subject) throws Exception {
    return mockMvc.perform(
        MockMvcRequestBuilders.post("/api/days").header("X-Dev-Subject", subject));
  }

  private static JsonNode json(ResultActions result) throws Exception {
    return JSON.readTree(result.andReturn().getResponse().getContentAsString());
  }

  private static String guest() {
    return "guest:" + UUID.randomUUID();
  }

  private static <T> T join(Future<T> future) {
    try {
      return future.get();
    } catch (Exception e) {
      throw new AssertionError(e);
    }
  }
}
