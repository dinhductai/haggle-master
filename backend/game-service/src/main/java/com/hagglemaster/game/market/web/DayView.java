package com.hagglemaster.game.market.web;

import com.hagglemaster.game.shared.LineRef;
import java.util.List;

/**
 * {@code DayView} of docs/04-api.md. Built only from public facts: asking prices, never threshold
 * or cost.
 */
record DayView(
    String dayId,
    int number,
    String status,
    String timeslot,
    String weather,
    int clock,
    int deadline,
    long budget,
    long cashLeft,
    String position,
    List<ShoppingItemView> shoppingList,
    List<StallView> stalls) {

  record ShoppingItemView(String itemId, PurchaseView purchase) {}

  record PurchaseView(String stallId, long pricePaid) {}

  record StallView(
      String stallId,
      String sellerId,
      String location,
      List<String> flags,
      boolean banned,
      List<StallItemView> items,
      LineRef callout) {}

  /** {@code sessionStatus} is filled in once the courtroom exists (F1-09). */
  record StallItemView(String itemId, long askPrice, String sessionStatus) {}
}
