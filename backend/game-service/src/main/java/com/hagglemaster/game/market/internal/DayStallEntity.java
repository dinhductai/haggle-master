package com.hagglemaster.game.market.internal;

import com.hagglemaster.game.content.Personality;
import com.hagglemaster.game.content.StallFlag;
import com.hagglemaster.game.content.StallLocation;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Row of {@code market.day_stalls}: a stall as it is on one day. */
@Entity
@Table(schema = "market", name = "day_stalls")
class DayStallEntity {

  @EmbeddedId private Key key;

  @Column(name = "seller_id", nullable = false, updatable = false)
  private String sellerId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, updatable = false)
  private Personality personality;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, updatable = false)
  private StallLocation location;

  @JdbcTypeCode(SqlTypes.ARRAY)
  @Column(nullable = false, updatable = false, columnDefinition = "text[]")
  private String[] flags;

  @Column(nullable = false)
  private boolean banned;

  protected DayStallEntity() {}

  DayStallEntity(
      UUID dayId,
      String stallId,
      String sellerId,
      Personality personality,
      StallLocation location,
      Set<StallFlag> flags) {
    this.key = new Key(dayId, stallId);
    this.sellerId = sellerId;
    this.personality = personality;
    this.location = location;
    this.flags = flags.stream().map(Enum::name).sorted().toArray(String[]::new);
  }

  String stallId() {
    return key.stallId();
  }

  String sellerId() {
    return sellerId;
  }

  Personality personality() {
    return personality;
  }

  StallLocation location() {
    return location;
  }

  Set<StallFlag> flags() {
    Set<StallFlag> set = EnumSet.noneOf(StallFlag.class);
    Arrays.stream(flags).map(StallFlag::valueOf).forEach(set::add);
    return set;
  }

  boolean banned() {
    return banned;
  }

  void ban() {
    banned = true;
  }

  @Embeddable
  record Key(@Column(name = "day_id") UUID dayId, @Column(name = "stall_id") String stallId)
      implements Serializable {}
}
