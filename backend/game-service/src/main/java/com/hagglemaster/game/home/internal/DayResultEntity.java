package com.hagglemaster.game.home.internal;

import com.hagglemaster.game.home.domain.HomeJudge;
import com.hagglemaster.game.home.domain.Reason;
import com.hagglemaster.game.home.domain.Verdict;
import com.hagglemaster.game.shared.GameClock;
import com.hagglemaster.game.shared.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Arrays;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Row of {@code home.day_results}; written once, when the player gets home. */
@Entity
@Table(schema = "home", name = "day_results")
class DayResultEntity {

  @Id
  @Column(name = "day_id")
  private UUID dayId;

  @Column(name = "player_id", nullable = false)
  private UUID playerId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private Verdict verdict;

  @JdbcTypeCode(SqlTypes.ARRAY)
  @Column(nullable = false, columnDefinition = "text[]")
  private String[] reasons;

  @Column(nullable = false)
  private String outcome;

  @Column(name = "total_market", nullable = false)
  private long totalMarket;

  @Column(name = "total_paid", nullable = false)
  private long totalPaid;

  @Column(name = "change_to_mom", nullable = false)
  private long changeToMom;

  @Column(nullable = false)
  private long savings;

  @Column(nullable = false)
  private int arrival;

  @Column(nullable = false)
  private boolean late;

  @Column(name = "court_wins", nullable = false)
  private int courtWins;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  protected DayResultEntity() {}

  DayResultEntity(UUID dayId, UUID playerId, HomeJudge.Judgement judgement, Instant now) {
    this.dayId = dayId;
    this.playerId = playerId;
    this.verdict = judgement.verdict();
    this.reasons = judgement.reasons().stream().map(Reason::name).toArray(String[]::new);
    this.outcome = judgement.outcome();
    this.totalMarket = judgement.totalMarket().vnd();
    this.totalPaid = judgement.totalPaid().vnd();
    this.changeToMom = judgement.changeToMom().vnd();
    this.savings = judgement.savings().vnd();
    this.arrival = judgement.arrival().minutes();
    this.late = judgement.late();
    this.courtWins = judgement.courtWins();
    this.createdAt = now;
  }

  HomeJudge.Judgement toJudgement() {
    return new HomeJudge.Judgement(
        verdict,
        Arrays.stream(reasons).map(Reason::valueOf).toList(),
        outcome,
        Money.of(totalMarket),
        Money.of(totalPaid),
        Money.of(changeToMom),
        Money.of(savings),
        GameClock.ofMinutes(arrival),
        late,
        courtWins);
  }
}
