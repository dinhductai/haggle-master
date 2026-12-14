package com.hagglemaster.game.content;

/**
 * Something bought with piggy-bank money ({@code content/shop.yaml}). Name and description live
 * under {@code shop.<id>.*}.
 *
 * @param price VND, a multiple of 1,000
 */
public record ShopItem(String id, long price, Kind kind) {

  /** Skills change server rules; snacks only count in stats. */
  public enum Kind {
    SKILL,
    SNACK
  }
}
