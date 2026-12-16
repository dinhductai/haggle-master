package com.hagglemaster.game.market.internal;

import com.hagglemaster.game.content.Timeslot;
import com.hagglemaster.game.content.Weather;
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
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Row of {@code market.days} with its shopping list. */
@Entity
@Table(schema = "market", name = "days")
class DayEntity {

  enum Status {
    SHOPPING,
    FINISHED
  }

  private static final int LAST_MINUTE = 23 * 60 + 59;

  @Id private UUID id;

  @Column(name = "player_id", nullable = false, updatable = false)
  private UUID playerId;

  @Column(nullable = false, updatable = false)
  private int number;

  @Column(nullable = false, updatable = false)
  private long seed;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, updatable = false)
  private Timeslot timeslot;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, updatable = false)
  private Weather weather;

  @Column(nullable = false)
  private int clock;

  @Column(nullable = false, updatable = false)
  private int deadline;

  @Column(nullable = false, updatable = false)
  private long budget;

  @Column(name = "cash_spent", nullable = false)
  private long cashSpent;

  @Column(nullable = false)
  private String position;

  @Column(nullable = false)
  private boolean gossiped;

  @Column(name = "pickpocket_loss", nullable = false)
  private long pickpocketLoss;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private Status status;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "finished_at")
  private Instant finishedAt;

  @Version private long version;

  @ElementCollection
  @CollectionTable(
      schema = "market",
      name = "shopping_items",
      joinColumns = @JoinColumn(name = "day_id"))
  private List<ShoppingItem> shoppingItems = new ArrayList<>();

  protected DayEntity() {}

  DayEntity(
      UUID id,
      UUID playerId,
      int number,
      long seed,
      Timeslot timeslot,
      Weather weather,
      int clock,
      int deadline,
      long budget,
      String position,
      List<String> shoppingList,
      Instant createdAt) {
    this.id = id;
    this.playerId = playerId;
    this.number = number;
    this.seed = seed;
    this.timeslot = timeslot;
    this.weather = weather;
    this.clock = clock;
    this.deadline = deadline;
    this.budget = budget;
    this.position = position;
    this.status = Status.SHOPPING;
    this.createdAt = createdAt;
    shoppingList.forEach(itemId -> shoppingItems.add(new ShoppingItem(itemId, null, null)));
  }

  UUID id() {
    return id;
  }

  UUID playerId() {
    return playerId;
  }

  int number() {
    return number;
  }

  long seed() {
    return seed;
  }

  Timeslot timeslot() {
    return timeslot;
  }

  Weather weather() {
    return weather;
  }

  int clock() {
    return clock;
  }

  int deadline() {
    return deadline;
  }

  long budget() {
    return budget;
  }

  long cashSpent() {
    return cashSpent;
  }

  String position() {
    return position;
  }

  boolean gossiped() {
    return gossiped;
  }

  long pickpocketLoss() {
    return pickpocketLoss;
  }

  void recordGossip() {
    gossiped = true;
  }

  /** The pickpocket takes cash once a day, never more than is left. */
  void recordPickpocket(long amount) {
    if (pickpocketLoss > 0) {
      throw new IllegalStateException("Already pickpocketed today");
    }
    if (amount <= 0 || cashSpent + amount > budget) {
      throw new IllegalStateException("Pickpocket takes more than is left: " + amount);
    }
    pickpocketLoss = amount;
  }

  Status status() {
    return status;
  }

  List<ShoppingItem> shoppingItems() {
    return List.copyOf(shoppingItems);
  }

  /** The clock stops at 23:59; the deadline guard ends the day long before. */
  void advanceClock(int minutes) {
    clock = Math.min(clock + minutes, LAST_MINUTE);
  }

  void finish() {
    status = Status.FINISHED;
  }

  void moveTo(String position) {
    this.position = position;
  }

  void recordPurchase(String itemId, String stallId, long price) {
    for (int i = 0; i < shoppingItems.size(); i++) {
      ShoppingItem item = shoppingItems.get(i);
      if (item.itemId().equals(itemId)) {
        if (item.pricePaid() != null) {
          throw new IllegalStateException("Item already bought: " + itemId);
        }
        if (cashSpent + pickpocketLoss + price > budget) {
          throw new IllegalStateException("Purchase exceeds the budget");
        }
        shoppingItems.set(i, new ShoppingItem(itemId, stallId, price));
        cashSpent += price;
        return;
      }
    }
    throw new IllegalStateException("Item not on the list: " + itemId);
  }

  /** {@code purchasedStallId} and {@code pricePaid} are both null until the item is bought. */
  @Embeddable
  record ShoppingItem(
      @Column(name = "item_id", nullable = false) String itemId,
      @Column(name = "purchased_stall_id") String purchasedStallId,
      @Column(name = "price_paid") Long pricePaid) {}
}
