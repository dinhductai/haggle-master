package com.hagglemaster.game.courtroom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hagglemaster.game.SecretScan;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Sharp Eye from the piggy-bank shop to the courtroom, on a copy of the fixture where ba-tu's scale
 * is always rigged: without the skill the flag and the "rigged scale" complaint stay hidden; with
 * it the day shows the flag, the court offers the complaint and it lowers the ask.
 */
@SpringBootTest(properties = "game.rate-limit.actions-per-second=100")
@ActiveProfiles("dev-noauth")
@AutoConfigureMockMvc
@Testcontainers
class SharpEyeIT {

  @Container @ServiceConnection
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7");

  private static final JsonMapper JSON = JsonMapper.builder().build();
  private static final Path FIXTURE = Path.of("src", "test", "resources", "content-fixture");
  private static final String STALL = "ba-tu-beef";

  @DynamicPropertySource
  static void scaleAlwaysRigged(DynamicPropertyRegistry registry) throws IOException {
    Path dir = Files.createTempDirectory("content-sharp-eye");
    try (Stream<Path> files = Files.list(FIXTURE)) {
      for (Path file : files.toList()) {
        Files.copy(file, dir.resolve(file.getFileName()));
      }
    }
    Path sellers = dir.resolve("sellers.yaml");
    String text = Files.readString(sellers, StandardCharsets.UTF_8);
    String rigged = text.replace("RIGGED_SCALE: 0.15", "RIGGED_SCALE: 1.0");
    if (rigged.equals(text)) {
      throw new IllegalStateException("The fixture no longer gives ba-tu a RIGGED_SCALE chance");
    }
    Files.writeString(sellers, rigged, StandardCharsets.UTF_8);
    registry.add("game.content.dir", dir::toString);
  }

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
  void withoutSharpEyeTheRiggedScaleStaysHidden() throws Exception {
    JsonNode day = json(call(post("/api/days")).andExpect(status().isCreated()));

    assertThat(stall(day).get("flags"))
        .extracting(JsonNode::asString)
        .doesNotContain("RIGGED_SCALE");
    JsonNode session = json(enter(day).andExpect(status().isOk()));
    assertThat(session.get("complaints").findValuesAsString("id")).doesNotContain("rigged-scale");
    complain(session.get("sessionId").asString())
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("COMPLAINT_NOT_AVAILABLE"));
  }

  @Test
  void sharpEyeBoughtWithThePiggyBankCatchesTheRiggedScale() throws Exception {
    jdbc.sql("UPDATE player.players SET piggy_balance = 40000 WHERE id = :id")
        .param("id", playerId)
        .update();
    call(post("/api/shop/purchases")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"itemId\":\"SHARP_EYE\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.piggyBalance").value(0));

    JsonNode day = json(call(post("/api/days")).andExpect(status().isCreated()));
    assertThat(stall(day).get("flags")).extracting(JsonNode::asString).contains("RIGGED_SCALE");
    long ask = stall(day).get("items").get(0).get("askPrice").asLong();

    JsonNode session = json(enter(day).andExpect(status().isOk()));
    assertThat(session.get("complaints").findValuesAsString("id")).contains("rigged-scale");

    JsonNode result =
        json(complain(session.get("sessionId").asString()).andExpect(status().isOk()));
    assertThat(result.get("outcome").asString()).isEqualTo("COMPLAINT_VALID");
    assertThat(result.get("session").get("currentAsk").asLong()).isLessThan(ask);
  }

  private ResultActions enter(JsonNode day) throws Exception {
    return call(
        post("/api/days/" + day.get("dayId").asString() + "/stalls/" + STALL + "/enter")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"itemId\":\"beef\"}"));
  }

  private ResultActions complain(String sessionId) throws Exception {
    return call(
        post("/api/court-sessions/" + sessionId + "/complaints")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"complaintId\":\"rigged-scale\"}"));
  }

  private ResultActions call(MockHttpServletRequestBuilder request) throws Exception {
    return mockMvc.perform(request.header("X-Dev-Subject", subject));
  }

  private static JsonNode stall(JsonNode dayView) {
    for (JsonNode stall : dayView.get("stalls")) {
      if (stall.get("stallId").asString().equals(STALL)) {
        return stall;
      }
    }
    throw new AssertionError("No stall " + STALL);
  }

  private static JsonNode json(ResultActions result) {
    try {
      JsonNode json = JSON.readTree(result.andReturn().getResponse().getContentAsString());
      SecretScan.assertNoSecrets(json);
      return json;
    } catch (Exception e) {
      throw new AssertionError(e);
    }
  }
}
