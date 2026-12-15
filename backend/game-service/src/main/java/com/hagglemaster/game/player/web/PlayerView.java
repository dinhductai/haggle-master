package com.hagglemaster.game.player.web;

import com.hagglemaster.game.player.PlayerProfile;
import java.util.List;

/** The player as the client sees it (docs/04-api.md section 2). */
public record PlayerView(
    String playerId,
    String kind,
    String displayName,
    Integer guestTag,
    long piggyBalance,
    List<String> skills,
    StatsView stats) {

  public static PlayerView of(PlayerProfile p) {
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

  public record StatsView(int daysPlayed, int courtWins, int punishments, long bestSavings) {}
}
