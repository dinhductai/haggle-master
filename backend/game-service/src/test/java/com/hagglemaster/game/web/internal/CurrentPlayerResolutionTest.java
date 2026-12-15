package com.hagglemaster.game.web.internal;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hagglemaster.game.shared.PlayerId;
import com.hagglemaster.game.web.CurrentPlayer;
import com.hagglemaster.game.web.CurrentPlayerLookup;
import com.hagglemaster.game.web.PlayerSubject;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(CurrentPlayerResolutionTest.PlayerProbeController.class)
@Import({CurrentPlayerResolutionTest.PlayerProbeController.class, DevHeaderSubjectResolver.class})
@ActiveProfiles(DevNoAuthGuard.PROFILE)
class CurrentPlayerResolutionTest {

  private static final PlayerId ALICE = PlayerId.of(UUID.randomUUID());

  @Autowired private MockMvc mockMvc;

  @MockitoBean private CurrentPlayerLookup lookup;

  @Test
  void currentPlayerComesFromTheLookup() throws Exception {
    given(lookup.lookup(new PlayerSubject("guest:alice")))
        .willReturn(new CurrentPlayer(ALICE, Set.of("SHARP_EYE")));

    mockMvc
        .perform(get("/probe/player").header(DevHeaderSubjectResolver.HEADER, "guest:alice"))
        .andExpect(status().isOk())
        .andExpect(content().string(ALICE + " SHARP_EYE"));
  }

  @Test
  void noSubjectMeansNoLookup() throws Exception {
    mockMvc
        .perform(get("/probe/player"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
  }

  /** Nested in a test class, so component scanning of other tests never picks it up. */
  @RestController
  static class PlayerProbeController {

    @GetMapping("/probe/player")
    String player(CurrentPlayer player) {
      return player.id() + " " + String.join(",", player.skills());
    }
  }
}
