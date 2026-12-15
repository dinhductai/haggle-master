package com.hagglemaster.game.player.internal;

import com.hagglemaster.game.player.PlayerKind;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Row of {@code player.players}. Rows are inserted by {@link PlayerRegistration}, not here. */
@Entity
@Table(schema = "player", name = "players")
class PlayerEntity {

  @Id private UUID id;

  @Column(nullable = false, updatable = false)
  private String subject;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private PlayerKind kind;

  @Column(name = "display_name")
  private String displayName;

  @Column(name = "piggy_balance", nullable = false)
  private long piggyBalance;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Version private long version;

  @ElementCollection
  @CollectionTable(
      schema = "player",
      name = "player_skills",
      joinColumns = @JoinColumn(name = "player_id"))
  private Set<OwnedSkill> skills = new HashSet<>();

  protected PlayerEntity() {}

  UUID id() {
    return id;
  }

  String subject() {
    return subject;
  }

  PlayerKind kind() {
    return kind;
  }

  String displayName() {
    return displayName;
  }

  long piggyBalance() {
    return piggyBalance;
  }

  void withdraw(long vnd) {
    if (vnd < 0 || vnd > piggyBalance) {
      throw new IllegalStateException("Cannot withdraw " + vnd + " from " + piggyBalance);
    }
    piggyBalance -= vnd;
  }

  void addSkill(String skillId, Instant now) {
    if (skills.stream().anyMatch(s -> s.skillId().equals(skillId))) {
      throw new IllegalStateException("Skill already owned: " + skillId);
    }
    skills.add(new OwnedSkill(skillId, now));
  }

  void deposit(long vnd) {
    if (vnd < 0) {
      throw new IllegalArgumentException("Deposit must not be negative: " + vnd);
    }
    piggyBalance += vnd;
  }

  Set<OwnedSkill> skills() {
    return Set.copyOf(skills);
  }

  @Embeddable
  record OwnedSkill(
      @Column(name = "skill_id", nullable = false) String skillId,
      @Column(name = "acquired_at", nullable = false) Instant acquiredAt) {}
}
