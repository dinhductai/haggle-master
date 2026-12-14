package com.hagglemaster.game.player.web;

import com.hagglemaster.game.player.PlayerProfile;
import com.hagglemaster.game.player.Players;
import com.hagglemaster.game.web.PlayerSubject;
import java.util.List;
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

  record PlayerView(
      String playerId,
      String kind,
      String displayName,
      Integer guestTag,
      long piggyBalance,
      List<String> skills,
      StatsView stats) {

    static PlayerView of(PlayerProfile p) {
      return new PlayerView(
          p.id().toString(),
          p.kind().name(),
          p.displayName(),
          p.guestTag(),
          p.piggyBalance().vnd(),
          p.skills(),
          new StatsView(
              p.stats().daysPlayed(),
              p.stats().courtWins(),
              p.stats().punishments(),
              p.stats().bestSavings().vnd()));
    }
  }

  record StatsView(int daysPlayed, int courtWins, int punishments, long bestSavings) {}
}
