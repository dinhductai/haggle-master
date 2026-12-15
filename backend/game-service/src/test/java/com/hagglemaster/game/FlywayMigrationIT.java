package com.hagglemaster.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Starts the full context (default profile) against a real PostgreSQL so Flyway migrations actually
 * run.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class FlywayMigrationIT {

  /** Same major version as the compose and production images (docs/10-decisions.md). */
  @Container @ServiceConnection
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7");

  private static final List<String> MODULE_SCHEMAS =
      List.of("player", "market", "courtroom", "home", "shop");

  @Autowired private JdbcTemplate jdbcTemplate;

  @Autowired private MockMvc mockMvc;

  @Test
  void createsOneSchemaPerModule() {
    List<String> schemas =
        jdbcTemplate.queryForList(
            "SELECT schema_name FROM information_schema.schemata", String.class);

    assertThat(schemas).containsAll(MODULE_SCHEMAS);
  }

  @Test
  void createsPlayerTables() {
    List<String> tables =
        jdbcTemplate.queryForList(
            "SELECT table_name FROM information_schema.tables WHERE table_schema = 'player'",
            String.class);

    assertThat(tables).containsExactlyInAnyOrder("players", "player_skills", "player_stats");
  }

  @Test
  void createsMarketTables() {
    List<String> tables =
        jdbcTemplate.queryForList(
            "SELECT table_name FROM information_schema.tables WHERE table_schema = 'market'",
            String.class);

    assertThat(tables)
        .containsExactlyInAnyOrder("days", "shopping_items", "day_stalls", "stall_offers");
  }

  @Test
  void createsCourtroomTablesWithOneOpenSessionPerDay() {
    List<String> tables =
        jdbcTemplate.queryForList(
            "SELECT table_name FROM information_schema.tables WHERE table_schema = 'courtroom'",
            String.class);
    List<String> indexes =
        jdbcTemplate.queryForList(
            "SELECT indexname FROM pg_indexes WHERE schemaname = 'courtroom'", String.class);

    assertThat(tables).containsExactlyInAnyOrder("court_sessions", "court_events");
    assertThat(indexes).contains("one_open_session_per_day");
  }

  @Test
  void createsHomeTables() {
    List<String> tables =
        jdbcTemplate.queryForList(
            "SELECT table_name FROM information_schema.tables WHERE table_schema = 'home'",
            String.class);

    assertThat(tables).containsExactly("day_results");
  }

  @Test
  void recordsSuccessfulInitialMigration() {
    Boolean success =
        jdbcTemplate.queryForObject(
            "SELECT success FROM flyway_schema_history WHERE version = '1'", Boolean.class);

    assertThat(success).isTrue();
  }

  @Test
  void healthIsUpWithRealDatabase() throws Exception {
    mockMvc
        .perform(get("/api/health"))
        .andExpect(status().isOk())
        .andExpect(content().json("{\"status\":\"UP\"}", true));
  }

  @Test
  void openApiIsOffOutsideDevProfile() throws Exception {
    mockMvc
        .perform(get("/v3/api-docs"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("UNSUPPORTED_REQUEST"));
    mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isNotFound());
  }
}
