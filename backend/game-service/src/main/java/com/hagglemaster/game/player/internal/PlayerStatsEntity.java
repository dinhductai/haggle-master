package com.hagglemaster.game.player.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** Row of {@code player.player_stats}, one per player, created with the player. */
@Entity
@Table(schema = "player", name = "player_stats")
class PlayerStatsEntity {

  @Id
  @Column(name = "player_id")
  private UUID playerId;

  @Column(name = "days_played", nullable = false)
  private int daysPlayed;

  @Column(name = "court_wins", nullable = false)
  private int courtWins;

  @Column(nullable = false)
  private int punishments;

  @Column(name = "best_savings", nullable = false)
  private long bestSavings;

  @Column(name = "snacks_bought", nullable = false)
  private int snacksBought;

  protected PlayerStatsEntity() {}

  void snackBought() {
    snacksBought++;
  }

  void recordDay(boolean punished, long savings, int wins) {
    daysPlayed++;
    courtWins += wins;
    if (punished) {
      punishments++;
    }
    bestSavings = Math.max(bestSavings, savings);
  }

  int daysPlayed() {
    return daysPlayed;
  }

  int courtWins() {
    return courtWins;
  }

  int punishments() {
    return punishments;
  }

  long bestSavings() {
    return bestSavings;
  }
}
