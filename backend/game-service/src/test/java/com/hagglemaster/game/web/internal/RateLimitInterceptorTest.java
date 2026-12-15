package com.hagglemaster.game.web.internal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.bucket4j.TimeMeter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/** The limiter wired into MVC, with time frozen so the eleventh action is always refused. */
@WebMvcTest(RateLimitInterceptorTest.ActionProbeController.class)
@Import({
  RateLimitInterceptorTest.ActionProbeController.class,
  RateLimitInterceptorTest.FrozenTime.class,
  DevHeaderSubjectResolver.class
})
@ActiveProfiles(DevNoAuthGuard.PROFILE)
class RateLimitInterceptorTest {

  @Autowired private MockMvc mockMvc;

  @Test
  void theEleventhActionInASecondIsRateLimited() throws Exception {
    for (int i = 0; i < 10; i++) {
      act("guest:alice").andExpect(status().isOk());
    }

    act("guest:alice")
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
        .andExpect(header().string("Retry-After", "1"));
    act("guest:bob").andExpect(status().isOk());
  }

  @Test
  void readsAreNotLimited() throws Exception {
    for (int i = 0; i < 20; i++) {
      mockMvc
          .perform(get("/api/probe/read").header(DevHeaderSubjectResolver.HEADER, "guest:carol"))
          .andExpect(status().isOk());
    }
  }

  private ResultActions act(String subject) throws Exception {
    return mockMvc.perform(post("/api/probe/act").header(DevHeaderSubjectResolver.HEADER, subject));
  }

  @TestConfiguration
  static class FrozenTime {
    @Bean
    TimeMeter timeMeter() {
      return new RateLimiterTest.ManualTime();
    }
  }

  /** Nested in a test class, so component scanning of other tests never picks it up. */
  @RestController
  static class ActionProbeController {

    @PostMapping("/api/probe/act")
    String act() {
      return "ok";
    }

    @GetMapping("/api/probe/read")
    String read() {
      return "ok";
    }
  }
}
