package com.hagglemaster.game.market;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hagglemaster.game.SecretScan;
import com.hagglemaster.game.content.GameContent;
import com.hagglemaster.game.market.domain.Walking;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The gossip and the pickpocket over HTTP, on a copy of the fixture where both always happen: the
 * first walk that takes the stairs meets both, later walks meet neither, and mom's check sees the
 * missing cash.
 */
@SpringBootTest(properties = "game.rate-limit.actions-per-second=100")
@ActiveProfiles("dev-noauth")
@AutoConfigureMockMvc
@Testcontainers
class RandomEventsIT {

  @Container @ServiceConnection
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7");

  private static final JsonMapper JSON = JsonMapper.builder().build();
  private static final Path FIXTURE = Path.of("src", "test", "resources", "content-fixture");
  private static final String UPSTAIRS_STALL = "co-hoa-fish"; // the fixture's only upper stall
  private static final String DOWNSTAIRS_STALL = "ba-tu-beef";

  @DynamicPropertySource
  static void eventsAlwaysHappen(DynamicPropertyRegistry registry) throws IOException {
    Path dir = Files.createTempDirectory("content-events");
    try (Stream<Path> files = Files.list(FIXTURE)) {
      for (Path file : files.toList()) {
        Files.copy(file, dir.resolve(file.getFileName()));
      }
    }
    Path sellers = dir.resolve("sellers.yaml");
    String text =
        Files.readString(sellers, StandardCharsets.UTF_8)
            .replace("gossipChance: 0.0", "gossipChance: 1.0")
            .replace("pickpocketChance: 0.0", "pickpocketChance: 1.0");
    Files.writeString(sellers, text, StandardCharsets.UTF_8);
    registry.add("game.content.dir", dir::toString);
  }

  @Autowired private MockMvc mockMvc;
  @Autowired private GameContent content;

  private final String subject = "guest:" + UUID.randomUUID();

  @Test
  void theFirstWalkUpTheStairsMeetsBothEventsAndLaterWalksMeetNone() throws Exception {
    JsonNode day = call(post("/api/days"));
    String dayId = day.get("dayId").asString();
    long budget = day.get("budget").asLong();
    int start = day.get("clock").asInt();

    JsonNode upstairs = enter(dayId, UPSTAIRS_STALL, "carp");

    assertThat(upstairs.get("events"))
        .extracting(JsonNode::asString)
        .containsExactly("GOSSIP", "PICKPOCKET");
    assertThat(upstairs.get("cashLeft").asLong()).isEqualTo(budget - 20_000);
    Walking walking = new Walking(content.layout());
    int walk =
        walking.minutes(
            walking.entrance(), Walking.standingPoint(content.stall(UPSTAIRS_STALL).orElseThrow()));
    assertThat(upstairs.get("clock").asInt()).isEqualTo(start + 10 + walk + 1);

    JsonNode downstairs = enter(dayId, DOWNSTAIRS_STALL, "beef");
    assertThat(downstairs.get("events")).isEmpty();
    assertThat(downstairs.get("cashLeft").asLong()).isEqualTo(budget - 20_000);

    JsonNode current = call(get("/api/days/current"));
    assertThat(current.get("cashLeft").asLong()).isEqualTo(budget - 20_000);

    JsonNode result = call(post("/api/days/" + dayId + "/go-home"));
    assertThat(result.get("events")).isEmpty();
    assertThat(result.get("lostToPickpocket").asLong()).isEqualTo(20_000);
    // Nothing bought: mom sees 20,000 missing from her change.
    assertThat(result.get("changeToMom").asLong()).isEqualTo(budget - 20_000);
    assertThat(result.get("reasons"))
        .extracting(JsonNode::asString)
        .contains("MISSING_ITEM", "OVERPAID");
  }

  @Test
  void theNeighbourDoesNotStopAPlayerOnTheWayHome() throws Exception {
    JsonNode day = call(post("/api/days"));

    JsonNode result = call(post("/api/days/" + day.get("dayId").asString() + "/go-home"));

    assertThat(result.get("events")).isEmpty();
    assertThat(result.get("lostToPickpocket").asLong()).isZero();
  }

  private JsonNode enter(String dayId, String stallId, String itemId) throws Exception {
    return call(
        post("/api/days/" + dayId + "/stalls/" + stallId + "/enter")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"itemId\":\"" + itemId + "\"}"));
  }

  private JsonNode call(MockHttpServletRequestBuilder request) throws Exception {
    var response =
        mockMvc
            .perform(request.header("X-Dev-Subject", subject))
            .andExpect(status().is2xxSuccessful())
            .andReturn()
            .getResponse();
    JsonNode json = JSON.readTree(response.getContentAsString());
    SecretScan.assertNoSecrets(json);
    return json;
  }
}
