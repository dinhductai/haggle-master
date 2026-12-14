package com.hagglemaster.game.health;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.health.actuate.endpoint.IndicatedHealthDescriptor;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(HealthController.class)
class HealthControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private HealthEndpoint healthEndpoint;

  @Test
  void returnsOkWithStatusOnlyWhenUp() throws Exception {
    givenStatus(Status.UP);

    mockMvc
        .perform(get("/api/health"))
        .andExpect(status().isOk())
        .andExpect(content().json("{\"status\":\"UP\"}", true));
  }

  @Test
  void returnsServiceUnavailableWhenDown() throws Exception {
    givenStatus(Status.DOWN);

    mockMvc
        .perform(get("/api/health"))
        .andExpect(status().isServiceUnavailable())
        .andExpect(content().json("{\"status\":\"DOWN\"}", true));
  }

  @Test
  void returnsServiceUnavailableWhenOutOfService() throws Exception {
    givenStatus(Status.OUT_OF_SERVICE);

    mockMvc.perform(get("/api/health")).andExpect(status().isServiceUnavailable());
  }

  private void givenStatus(Status status) {
    // HealthDescriptor is sealed and its implementations have no public constructor; Mockito's
    // inline mock maker can still mock the final IndicatedHealthDescriptor.
    IndicatedHealthDescriptor descriptor = mock(IndicatedHealthDescriptor.class);
    given(descriptor.getStatus()).willReturn(status);
    given(healthEndpoint.health()).willReturn(descriptor);
  }
}
