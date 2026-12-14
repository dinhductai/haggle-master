package com.hagglemaster.game;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * The full context in the profiles used for local play: OpenAPI is on, and the dev header is
 * trusted. The datasource placeholders of application-dev.yml are filled with dummies; the
 * container connection replaces them.
 */
@SpringBootTest(properties = {"GAME_DB_USER=unused", "GAME_DB_PASSWORD=unused"})
@ActiveProfiles({"dev", "dev-noauth"})
@AutoConfigureMockMvc
@Testcontainers
class DevProfileIT {

  @Container @ServiceConnection
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7");

  @Autowired private MockMvc mockMvc;

  @Test
  void servesOpenApiDocument() throws Exception {
    mockMvc
        .perform(get("/v3/api-docs"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.openapi").exists())
        .andExpect(jsonPath("$.paths['/api/health']").exists());
  }

  @Test
  void servesSwaggerUi() throws Exception {
    mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
  }
}
