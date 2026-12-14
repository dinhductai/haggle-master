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

  private final Map<String, Item> items;
  private final SellerCatalog sellerCatalog;
  private final Map<String, SellerCatalog.Seller> sellers;
  private final Map<String, Complaint> complaints;
  private final Dialogue dialogue;
  private final Outcomes outcomes;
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
    this.items = byId(items, Item::id);
    this.sellerCatalog = sellerCatalog;
    this.sellers = byId(sellerCatalog.sellers(), SellerCatalog.Seller::id);
    this.complaints = byId(complaints, Complaint::id);
    this.dialogue = dialogue;
    this.outcomes = outcomes;
    this.shopItems = byId(shopItems, ShopItem::id);
    this.layout = layout;
    this.stalls = byId(layout.stalls(), MarketLayout.Stall::id);
  }

  public List<Item> items() {
    return List.copyOf(items.values());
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
    return List.copyOf(complaints.values());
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
    return List.copyOf(shopItems.values());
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

  /** First occurrence wins; duplicates are reported by the validator before this is used. */
  private static <T> Map<String, T> byId(List<T> values, Function<T, String> id) {
    Map<String, T> map = new LinkedHashMap<>();
    if (values != null) {
      values.forEach(value -> map.putIfAbsent(id.apply(value), value));
    }
    return Collections.unmodifiableMap(map);
  }
}
