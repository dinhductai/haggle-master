package com.hagglemaster.game.market.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

/**
 * Row of {@code market.stall_offers}: the prices of one item at one stall for the day. {@code
 * threshold} and {@code cost} are secrets of the server.
 */
@Entity
@Table(schema = "market", name = "stall_offers")
class StallOfferEntity {

  @EmbeddedId private Key key;

  @Column(name = "market_price", nullable = false, updatable = false)
  private long marketPrice;

  @Column(name = "initial_ask", nullable = false, updatable = false)
  private long initialAsk;

  @Column(nullable = false, updatable = false)
  private long threshold;

  @Column(nullable = false, updatable = false)
  private long cost;

  @Column(name = "reputation_markup", nullable = false, precision = 4, scale = 2)
  private BigDecimal reputationMarkup;

  protected StallOfferEntity() {}

  StallOfferEntity(
      UUID dayId,
      String stallId,
      String itemId,
      long marketPrice,
      long initialAsk,
      long threshold,
      long cost) {
    this.key = new Key(dayId, stallId, itemId);
    this.marketPrice = marketPrice;
    this.initialAsk = initialAsk;
    this.threshold = threshold;
    this.cost = cost;
    this.reputationMarkup = BigDecimal.ONE.setScale(2);
  }

  String stallId() {
    return key.stallId();
  }

  String itemId() {
    return key.itemId();
  }

  long marketPrice() {
    return marketPrice;
  }

  long initialAsk() {
    return initialAsk;
  }

  long threshold() {
    return threshold;
  }

  long cost() {
    return cost;
  }

  BigDecimal reputationMarkup() {
    return reputationMarkup;
  }

  void applyReputationMarkup(BigDecimal markup) {
    reputationMarkup = markup.setScale(2, RoundingMode.HALF_UP);
  }

  @Embeddable
  record Key(
      @Column(name = "day_id") UUID dayId,
      @Column(name = "stall_id") String stallId,
      @Column(name = "item_id") String itemId)
      implements Serializable {}
}
