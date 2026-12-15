package com.hagglemaster.game.player.web;

import com.hagglemaster.game.player.Players;
import com.hagglemaster.game.web.PlayerSubject;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code GET /api/me} (docs/04-api.md section 2). The first call creates the player. */
@RestController
class MeController {

  private final Players players;

  MeController(Players players) {
    this.players = players;
  }

  @GetMapping("/api/me")
  PlayerView me(PlayerSubject subject) {
    return PlayerView.of(players.profile(players.register(subject)));
  }
}
