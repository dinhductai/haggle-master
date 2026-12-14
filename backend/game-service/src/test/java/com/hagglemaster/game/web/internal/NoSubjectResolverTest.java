package com.hagglemaster.game.web.internal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

/** Without profile dev-noauth the header is ignored: nobody can choose their identity. */
@WebMvcTest(DevSubjectHeaderTest.SubjectProbeController.class)
@Import({DevSubjectHeaderTest.SubjectProbeController.class, DevHeaderSubjectResolver.class})
class NoSubjectResolverTest {

  @Autowired private MockMvc mockMvc;

  @Test
  void devHeaderIsIgnoredOutsideDevNoAuth() throws Exception {
    mockMvc
        .perform(get("/probe/me").header(DevHeaderSubjectResolver.HEADER, "guest:alice"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
  }
}
