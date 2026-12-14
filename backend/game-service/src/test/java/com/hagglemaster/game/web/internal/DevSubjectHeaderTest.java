package com.hagglemaster.game.web.internal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hagglemaster.game.web.PlayerSubject;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(DevSubjectHeaderTest.SubjectProbeController.class)
@Import({DevSubjectHeaderTest.SubjectProbeController.class, DevHeaderSubjectResolver.class})
@ActiveProfiles(DevNoAuthGuard.PROFILE)
class DevSubjectHeaderTest {

  @Autowired private MockMvc mockMvc;

  @Test
  void headerBecomesTheSubject() throws Exception {
    mockMvc
        .perform(get("/probe/me").header(DevHeaderSubjectResolver.HEADER, "guest:alice"))
        .andExpect(status().isOk())
        .andExpect(content().string("guest:alice"));
  }

  @Test
  void missingBlankOrTooLongHeaderIsUnauthenticated() throws Exception {
    mockMvc
        .perform(get("/probe/me"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    mockMvc
        .perform(get("/probe/me").header(DevHeaderSubjectResolver.HEADER, " "))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    mockMvc
        .perform(
            get("/probe/me")
                .header(DevHeaderSubjectResolver.HEADER, "x".repeat(PlayerSubject.MAX_LENGTH + 1)))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
  }

  /** Nested in a test class, so component scanning of other tests never picks it up. */
  @RestController
  static class SubjectProbeController {

    @GetMapping("/probe/me")
    String me(PlayerSubject subject) {
      return subject.value();
    }
  }
}
