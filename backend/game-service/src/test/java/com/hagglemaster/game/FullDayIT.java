package com.hagglemaster.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hagglemaster.game.content.GameContent;
import com.hagglemaster.game.content.Personality;
import java.util.Comparator;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * M1's end-to-end test (docs/08-roadmap.md): start a day, enter a stall, complain, haggle, buy all
 * three items, go home, and find the savings in the piggy bank. Every response is scanned for
 * secret fields. The player is a test, not a human, so it peeks at the database to know which offer
 * a seller accepts; the rate limit is raised because it acts faster than 10 times a second.
 */
@SpringBootTest(properties = "game.rate-limit.actions-per-second=100")
@ActiveProfiles("dev-noauth")
@AutoConfigureMockMvc
@Testcontainers
class FullDayIT {

  @Container @ServiceConnection
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7");

  private static final JsonMapper JSON = JsonMapper.builder().build();

  @Autowired private MockMvc mockMvc;
  @Autowired private JdbcClient jdbc;
  @Autowired private GameContent content;

  private final String subject = "guest:" + UUID.randomUUID();

  @Test
  void playAWholeDayAndSaveMoney() throws Exception {
    long piggyBefore = call(get("/api/me")).get("piggyBalance").asLong();
    JsonNode day = call(post("/api/days"));
    String dayId = day.get("dayId").asString();
    assertThat(day.get("shoppingList")).hasSize(3);

    long paid = 0;
    long market = 0;
    for (JsonNode entry : day.get("shoppingList")) {
      String itemId = entry.get("itemId").asString();
      Deal deal = bestDeal(dayId, itemId);

      JsonNode session =
          call(
              post("/api/days/" + dayId + "/stalls/" + deal.stallId() + "/enter")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"itemId\":\"" + itemId + "\"}"));
      String sessionId = session.get("sessionId").asString();
      assertThat(session.get("status").asString()).isEqualTo("OPEN");

      String complaint = session.get("complaints").get(0).get("id").asString();
      JsonNode complained =
          call(
              post("/api/court-sessions/" + sessionId + "/complaints")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"complaintId\":\"" + complaint + "\"}"));
      assertThat(complained.get("outcome").asString()).isIn("COMPLAINT_VALID", "COMPLAINT_INVALID");

      JsonNode bought =
          call(
              post("/api/court-sessions/" + sessionId + "/offers")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"amount\":" + deal.offer() + "}"));
      assertThat(bought.get("outcome").asString()).isIn("OFFER_ACCEPTED", "ACCEPTED_ASK");
      assertThat(bought.get("session").get("status").asString()).isEqualTo("BOUGHT");
      long price = bought.get("purchase").get("pricePaid").asLong();
      assertThat(price).isLessThanOrEqualTo(deal.offer());
      paid += price;
      market += deal.marketPrice();
    }

    JsonNode current = call(get("/api/days/current"));
    assertThat(current.get("shoppingList").findValues("purchase")).allMatch(p -> !p.isNull());
    assertThat(current.get("cashLeft").asLong()).isEqualTo(day.get("budget").asLong() - paid);

    JsonNode result = call(post("/api/days/" + dayId + "/go-home"));

    assertThat(paid).isLessThan(market);
    assertThat(result.get("verdict").asString()).isEqualTo("PRAISED");
    assertThat(result.get("totalPaid").asLong()).isEqualTo(paid);
    assertThat(result.get("totalMarket").asLong()).isEqualTo(market);
    assertThat(result.get("savings").asLong()).isEqualTo(market - paid);
    assertThat(result.get("piggyBalance").asLong()).isEqualTo(piggyBefore + market - paid);
    JsonNode me = call(get("/api/me"));
    assertThat(me.get("piggyBalance").asLong()).isEqualTo(piggyBefore + market - paid);
    assertThat(me.get("stats").get("daysPlayed").asInt()).isEqualTo(1);
  }

  /**
   * The stall where the lowest sure-to-be-accepted offer is cheapest: at least threshold plus the
   * seller's accept margin (docs/03-domain-rules.md section 5).
   */
  private Deal bestDeal(String dayId, String itemId) {
    return jdbc
        .sql(
            """
            SELECT o.stall_id, o.market_price, o.threshold, s.personality
            FROM market.stall_offers o
            JOIN market.day_stalls s ON s.day_id = o.day_id AND s.stall_id = o.stall_id
            WHERE o.day_id = :day AND o.item_id = :item
            """)
        .param("day", UUID.fromString(dayId))
        .param("item", itemId)
        .query(
            (rs, row) -> {
              long marketPrice = rs.getLong("market_price");
              double margin =
                  content
                      .personality(Personality.valueOf(rs.getString("personality")))
                      .acceptMargin();
              long offer =
                  (long) Math.ceil((rs.getLong("threshold") + margin * marketPrice) / 1000.0)
                      * 1000;
              return new Deal(rs.getString("stall_id"), marketPrice, offer);
            })
        .list()
        .stream()
        .min(Comparator.comparingLong(Deal::offer))
        .orElseThrow();
  }

  private record Deal(String stallId, long marketPrice, long offer) {}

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
