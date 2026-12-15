package com.hagglemaster.game.courtroom.internal;

import com.hagglemaster.game.courtroom.domain.CourtSession;
import com.hagglemaster.game.courtroom.domain.SessionStatus;
import com.hagglemaster.game.shared.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Row of {@code courtroom.court_sessions}; converts to and from the {@link CourtSession}. */
@Entity
@Table(schema = "courtroom", name = "court_sessions")
class CourtSessionEntity {

  @Id private UUID id;

  @Column(name = "day_id", nullable = false, updatable = false)
  private UUID dayId;

  @Column(name = "stall_id", nullable = false, updatable = false)
  private String stallId;

  @Column(name = "item_id", nullable = false, updatable = false)
  private String itemId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private SessionStatus status;

  @Column(nullable = false)
  private short dignity;

  @Column(name = "current_ask", nullable = false)
  private long currentAsk;

  @Column(nullable = false)
  private long threshold;

  @Column(name = "counter_count", nullable = false)
  private short counterCount;

  @JdbcTypeCode(SqlTypes.ARRAY)
  @Column(name = "used_complaints", nullable = false, columnDefinition = "text[]")
  private String[] usedComplaints;

  @Column(name = "price_paid")
  private Long pricePaid;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Version private long version;

  protected CourtSessionEntity() {}

  static CourtSessionEntity create(CourtSession session, Instant now) {
    CourtSessionEntity entity = new CourtSessionEntity();
    entity.id = session.id();
    entity.dayId = session.dayId();
    entity.stallId = session.stallId();
    entity.itemId = session.itemId();
    entity.createdAt = now;
    entity.update(session, now);
    return entity;
  }

  void update(CourtSession session, Instant now) {
    status = session.status();
    dignity = (short) session.dignity();
    currentAsk = session.currentAsk().vnd();
    threshold = session.threshold().vnd();
    counterCount = (short) session.counterCount();
    usedComplaints = session.usedComplaints().toArray(String[]::new);
    pricePaid = session.pricePaid() == null ? null : session.pricePaid().vnd();
    updatedAt = now;
  }

  CourtSession toDomain() {
    return new CourtSession(
        id,
        dayId,
        stallId,
        itemId,
        status,
        dignity,
        Money.of(currentAsk),
        Money.of(threshold),
        counterCount,
        new LinkedHashSet<>(Arrays.asList(usedComplaints)),
        pricePaid == null ? null : Money.of(pricePaid));
  }

  UUID dayId() {
    return dayId;
  }

  String stallId() {
    return stallId;
  }

  String itemId() {
    return itemId;
  }

  SessionStatus status() {
    return status;
  }
}
