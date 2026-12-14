package com.hagglemaster.game.content;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * All game content, loaded and validated once at startup. Immutable; safe to share between
 * requests. Lookups return {@link Optional} because ids also arrive from clients.
 */
public final class GameContent {

  private final List<Item> itemList;
  private final Map<String, Item> items;
  private final SellerCatalog sellerCatalog;
  private final Map<String, SellerCatalog.Seller> sellers;
  private final List<Complaint> complaintList;
  private final Map<String, Complaint> complaints;
  private final Dialogue dialogue;
  private final Outcomes outcomes;
  private final List<ShopItem> shopItemList;
  private final Map<String, ShopItem> shopItems;
  private final MarketLayout layout;
  private final Map<String, MarketLayout.Stall> stalls;

  public GameContent(
      List<Item> items,
      SellerCatalog sellerCatalog,
      List<Complaint> complaints,
      Dialogue dialogue,
      Outcomes outcomes,
      List<ShopItem> shopItems,
      MarketLayout layout) {
    this.itemList = listOf(items);
    this.items = byId(items, Item::id);
    this.sellerCatalog = sellerCatalog;
    this.sellers = byId(sellerCatalog.sellers(), SellerCatalog.Seller::id);
    this.complaintList = listOf(complaints);
    this.complaints = byId(complaints, Complaint::id);
    this.dialogue = dialogue;
    this.outcomes = outcomes;
    this.shopItemList = listOf(shopItems);
    this.shopItems = byId(shopItems, ShopItem::id);
    this.layout = layout;
    this.stalls = byId(layout.stalls(), MarketLayout.Stall::id);
  }

  /** In file order, as loaded (duplicates are rejected by validation). */
  public List<Item> items() {
    return itemList;
  }

  public Optional<Item> item(String id) {
    return Optional.ofNullable(items.get(id));
  }

  public SellerCatalog.Globals globals() {
    return sellerCatalog.globals();
  }

  public SellerCatalog.PersonalityParams personality(Personality personality) {
    return sellerCatalog.personalities().get(personality);
  }

  public SellerCatalog sellerCatalog() {
    return sellerCatalog;
  }

  public Optional<SellerCatalog.Seller> seller(String id) {
    return Optional.ofNullable(sellers.get(id));
  }

  public List<Complaint> complaints() {
    return complaintList;
  }

  public Optional<Complaint> complaint(String id) {
    return Optional.ofNullable(complaints.get(id));
  }

  public Dialogue dialogue() {
    return dialogue;
  }

  public Outcomes outcomes() {
    return outcomes;
  }

  public List<ShopItem> shopItems() {
    return shopItemList;
  }

  public Optional<ShopItem> shopItem(String id) {
    return Optional.ofNullable(shopItems.get(id));
  }

  public MarketLayout layout() {
    return layout;
  }

  public Optional<MarketLayout.Stall> stall(String id) {
    return Optional.ofNullable(stalls.get(id));
  }

  private static <T> List<T> listOf(List<T> values) {
    return values == null ? List.of() : List.copyOf(values);
  }

  /** First occurrence wins; duplicates are reported by the validator before this is used. */
  private static <T> Map<String, T> byId(List<T> values, Function<T, String> id) {
    Map<String, T> map = new LinkedHashMap<>();
    if (values != null) {
      values.forEach(value -> map.putIfAbsent(id.apply(value), value));
    }
    return Collections.unmodifiableMap(map);
  }
}
