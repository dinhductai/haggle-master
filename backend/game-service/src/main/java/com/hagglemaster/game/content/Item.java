package com.hagglemaster.game.content;

/**
 * A good sold in the market ({@code content/items.yaml}). Display text lives in the locale files
 * under {@code items.<id>.*}.
 *
 * @param basePrice price in VND before the daily variance, a multiple of 1,000
 * @param variance maximum relative daily deviation, e.g. 0.06 for plus or minus 6 percent
 */
public record Item(String id, Group group, long basePrice, double variance) {

  /** MEAT, FISH and VEG go on mom's list (one of each); DRY and FRUIT only decorate the market. */
  public enum Group {
    MEAT,
    FISH,
    VEG,
    DRY,
    FRUIT;

    public boolean onShoppingList() {
      return this == MEAT || this == FISH || this == VEG;
    }
  }
}
