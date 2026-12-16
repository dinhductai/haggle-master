package com.hagglemaster.game.player.web;

import com.hagglemaster.game.player.Players;
import com.hagglemaster.game.web.PlayerSubject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code POST /internal/players/merge} (docs/04-api.md section 6). Only the BFF calls it, right
 * after a guest signs in; the security configuration lets nothing else through.
 */
@RestController
class GuestMergeController {

  private final Players players;

  GuestMergeController(Players players) {
    this.players = players;
  }

  record MergeRequest(
      @NotBlank @Size(max = PlayerSubject.MAX_LENGTH) String guestSubject,
      @NotBlank @Size(max = PlayerSubject.MAX_LENGTH) String userSubject) {}

  record MergeResponse(Players.MergeOutcome outcome) {}

  @PostMapping("/internal/players/merge")
  MergeResponse merge(@Valid @RequestBody MergeRequest request) {
    return new MergeResponse(
        players.mergeGuest(
            new PlayerSubject(request.guestSubject()), new PlayerSubject(request.userSubject())));
  }
}
