package com.hagglemaster.game.content.internal;

import com.hagglemaster.game.content.Complaint;
import com.hagglemaster.game.content.GameContent;
import com.hagglemaster.game.content.Item;
import com.hagglemaster.game.content.MarketLayout;
import com.hagglemaster.game.content.Outcomes;
import com.hagglemaster.game.content.Personality;
import com.hagglemaster.game.content.SellerCatalog;
import com.hagglemaster.game.content.ShopItem;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * Semantic checks across content files (docs/03-domain-rules.md). Collects every problem before
 * failing so one run shows all mistakes, each as {@code file: id: problem}.
 */
public final class ContentValidator {

  private static final long MONEY_STEP = 1_000;
  private static final int MIN_DROP_PERCENT = 1;
  private static final int MAX_DROP_PERCENT = 15;
  private static final Pattern CLOCK = Pattern.compile("([01]\\d|2[0-3]):[0-5]\\d");
  private static final List<String> SELLER_SITUATIONS =
      List.of(
          "callout",
          "greet",
          "absurd",
          "counter",
          "final",
          "complaintValid",
          "complaintInvalid",
          "sold",
          "banned");

  private final List<String> problems = new ArrayList<>();
  private final GameContent content;

  private ContentValidator(GameContent content) {
    this.content = content;
  }

  /** Throws {@link InvalidContentException} listing every problem, or returns the content. */
  public static GameContent validate(GameContent content) {
    ContentValidator validator = new ContentValidator(content);
    validator.checkItems();
    validator.checkSellers();
    validator.checkComplaints();
    validator.checkDialogue();
    validator.checkOutcomes();
    validator.checkShop();
    validator.checkLayout();
    if (!validator.problems.isEmpty()) {
      throw new InvalidContentException(validator.problems);
    }
    return content;
  }

  private void checkItems() {
    String file = ContentLoader.ITEMS;
    List<Item> items = content.items();
    requireUniqueIds(file, items, Item::id);
    for (Item item : items) {
      require(item.group() != null, file, item.id(), "missing group");
      requireMoney(item.basePrice(), file, item.id(), "basePrice");
      require(
          item.variance() >= 0 && item.variance() < 0.5, file, item.id(), "variance in [0, 0.5)");
    }
    for (Item.Group group : Item.Group.values()) {
      if (group.onShoppingList()) {
        require(
            items.stream().anyMatch(i -> i.group() == group),
            file,
            group.name(),
            "no item in group");
      }
    }
  }

  private void checkSellers() {
    String file = ContentLoader.SELLERS;
    SellerCatalog catalog = content.sellerCatalog();
    SellerCatalog.Globals g = catalog.globals();
    if (g == null) {
      problems.add(file + ": missing globals");
    } else {
      require(g.costFactor() > 0 && g.costFactor() < 1, file, "globals", "costFactor in (0, 1)");
      require(g.moodRange() >= 0 && g.moodRange() < 0.1, file, "globals", "moodRange in [0, 0.1)");
      require(g.dignityPerSession() >= 1, file, "globals", "dignityPerSession >= 1");
      require(g.reputationMarkup() >= 1, file, "globals", "reputationMarkup >= 1");
      require(g.sweetTalkBonus() >= 1, file, "globals", "sweetTalkBonus >= 1");
      require(g.bannedPolicy() != null, file, "globals", "missing bannedPolicy");
      SellerCatalog.RandomEventOdds e = g.randomEvents();
      if (e == null) {
        problems.add(file + ": globals: missing randomEvents");
      } else {
        require(
            e.gossipChance() >= 0 && e.gossipChance() <= 1,
            file,
            "globals.randomEvents",
            "gossipChance in [0, 1]");
        require(e.gossipMinutes() >= 0, file, "globals.randomEvents", "gossipMinutes >= 0");
        require(
            e.pickpocketChance() >= 0 && e.pickpocketChance() <= 1,
            file,
            "globals.randomEvents",
            "pickpocketChance in [0, 1]");
        require(
            e.pickpocketAmount() >= 0 && e.pickpocketAmount() % 1000 == 0,
            file,
            "globals.randomEvents",
            "pickpocketAmount a non-negative multiple of 1000");
      }
    }
    Map<Personality, SellerCatalog.PersonalityParams> params = catalog.personalities();
    for (Personality personality : Personality.values()) {
      SellerCatalog.PersonalityParams p = params == null ? null : params.get(personality);
      if (p == null) {
        problems.add(file + ": " + personality + ": missing personality parameters");
      } else if (g != null) {
        checkPersonality(file, personality, p, g);
      }
    }
    List<SellerCatalog.Seller> sellers = nonNull(catalog.sellers());
    requireUniqueIds(file, sellers, SellerCatalog.Seller::id);
    for (SellerCatalog.Seller seller : sellers) {
      require(seller.personality() != null, file, seller.id(), "missing personality");
      if (seller.flagChances() != null) {
        seller
            .flagChances()
            .forEach(
                (flag, chance) ->
                    require(
                        chance != null && chance >= 0 && chance <= 1,
                        file,
                        seller.id(),
                        "flag chance of " + flag + " in [0, 1]"));
      }
    }
  }

  /** Keeps {@code cost <= threshold < initialAsk} for every mood in the configured range. */
  private void checkPersonality(
      String file,
      Personality personality,
      SellerCatalog.PersonalityParams p,
      SellerCatalog.Globals g) {
    String id = personality.name();
    require(
        p.thresholdFactor() * (1 - g.moodRange()) >= g.costFactor(),
        file,
        id,
        "thresholdFactor at lowest mood must stay >= costFactor");
    require(p.askMarkup() > p.thresholdFactor(), file, id, "askMarkup > thresholdFactor");
    require(p.complaintDropFactor() > 0, file, id, "complaintDropFactor > 0");
    require(p.concession() > 0 && p.concession() <= 1, file, id, "concession in (0, 1]");
    require(p.acceptMargin() >= 0, file, id, "acceptMargin >= 0");
    require(p.patience() >= 0, file, id, "patience >= 0");
  }

  private void checkComplaints() {
    String file = ContentLoader.COMPLAINTS;
    List<Complaint> complaints = content.complaints();
    requireUniqueIds(file, complaints, Complaint::id);
    for (Complaint c : complaints) {
      List<String> appliesTo = nonNull(c.appliesTo());
      require(!appliesTo.isEmpty(), file, c.id(), "appliesTo is empty");
      for (String itemId : appliesTo) {
        require(
            Complaint.ANY_ITEM.equals(itemId) || content.item(itemId).isPresent(),
            file,
            c.id(),
            "unknown item '" + itemId + "'");
      }
      if (c.requiresSkill() != null) {
        require(
            content
                .shopItem(c.requiresSkill())
                .filter(s -> s.kind() == ShopItem.Kind.SKILL)
                .isPresent(),
            file,
            c.id(),
            "requiresSkill '" + c.requiresSkill() + "' is not a skill in shop.yaml");
      }
      require(
          c.validWhen() != null && !c.validWhen().isEmpty(),
          file,
          c.id(),
          "validWhen must have at least one condition");
      if (c.validWhen() != null) {
        requireClock(c.validWhen().clockAtLeast(), file, c.id(), "clockAtLeast");
        requireClock(c.validWhen().clockBefore(), file, c.id(), "clockBefore");
      }
      require(
          c.dropPercent() >= MIN_DROP_PERCENT && c.dropPercent() <= MAX_DROP_PERCENT,
          file,
          c.id(),
          "dropPercent in " + MIN_DROP_PERCENT + ".." + MAX_DROP_PERCENT);
    }
  }

  private void checkDialogue() {
    String file = ContentLoader.DIALOGUE;
    Map<String, Integer> counts = content.dialogue().lineCounts();
    counts.forEach((key, count) -> require(count >= 1, file, key, "needs at least one line"));
    for (String situation : SELLER_SITUATIONS) {
      for (Personality personality : Personality.values()) {
        String key = "seller." + situation + "." + personality;
        require(counts.containsKey(key), file, key, "missing");
      }
    }
  }

  private void checkOutcomes() {
    String file = ContentLoader.OUTCOMES;
    Outcomes outcomes = content.outcomes();
    require(!nonNull(outcomes.punished()).isEmpty(), file, "punished", "is empty");
    require(!nonNull(outcomes.late()).isEmpty(), file, "late", "is empty");
    require(!nonNull(outcomes.praised()).isEmpty(), file, "praised", "is empty");
    List<String> all = new ArrayList<>(nonNull(outcomes.punished()));
    all.addAll(nonNull(outcomes.late()));
    all.addAll(nonNull(outcomes.praised()));
    requireUniqueIds(file, all, Function.identity());
  }

  private void checkShop() {
    String file = ContentLoader.SHOP;
    List<ShopItem> items = content.shopItems();
    requireUniqueIds(file, items, ShopItem::id);
    for (ShopItem item : items) {
      require(item.kind() != null, file, item.id(), "missing kind");
      requireMoney(item.price(), file, item.id(), "price");
    }
  }

  private void checkLayout() {
    String file = ContentLoader.LAYOUT;
    MarketLayout layout = content.layout();
    require(layout.walkSpeedPxPerMinute() > 0, file, "layout", "walkSpeedPxPerMinute > 0");
    require(layout.homeWalkMinutes() >= 0, file, "layout", "homeWalkMinutes >= 0");
    List<MarketLayout.Floor> floors = nonNull(layout.floors());
    requireUniqueIds(file, floors, MarketLayout.Floor::id);
    Set<String> floorIds = new HashSet<>();
    floors.forEach(f -> floorIds.add(f.id()));
    requirePoint(layout.entrance(), floorIds, file, "entrance");
    for (MarketLayout.Stairs stairs : nonNull(layout.stairs())) {
      requirePoint(stairs.bottom(), floorIds, file, stairs.id() + ".bottom");
      requirePoint(stairs.top(), floorIds, file, stairs.id() + ".top");
      require(stairs.lengthPx() > 0, file, stairs.id(), "lengthPx > 0");
    }
    List<MarketLayout.Stall> stalls = nonNull(layout.stalls());
    requireUniqueIds(file, stalls, MarketLayout.Stall::id);
    for (MarketLayout.Stall stall : stalls) {
      checkStall(file, stall, floorIds);
    }
    for (Item item : content.items()) {
      if (item.group() != null && item.group().onShoppingList()) {
        require(
            stalls.stream().anyMatch(s -> nonNull(s.items()).contains(item.id())),
            file,
            item.id(),
            "shopping-list item is not sold by any stall");
      }
    }
  }

  private void checkStall(String file, MarketLayout.Stall stall, Set<String> floorIds) {
    String id = stall.id();
    require(content.seller(stall.sellerId()).isPresent(), file, id, "unknown seller");
    require(floorIds.contains(stall.floor()), file, id, "unknown floor '" + stall.floor() + "'");
    require(stall.location() != null, file, id, "missing location");
    require(
        stall.xMin() < stall.xMax()
            && stall.standX() >= stall.xMin()
            && stall.standX() <= stall.xMax(),
        file,
        id,
        "needs xMin < xMax and standX inside");
    List<String> items = nonNull(stall.items());
    require(!items.isEmpty(), file, id, "sells nothing");
    items.forEach(
        itemId ->
            require(content.item(itemId).isPresent(), file, id, "unknown item '" + itemId + "'"));
  }

  private void requirePoint(
      MarketLayout.FloorPoint point, Set<String> floorIds, String file, String id) {
    require(
        point != null && floorIds.contains(point.floor()), file, id, "unknown or missing floor");
  }

  private void requireMoney(long amount, String file, String id, String field) {
    require(
        amount > 0 && amount % MONEY_STEP == 0,
        file,
        id,
        field + " must be positive and a multiple of 1000");
  }

  private void requireClock(String clock, String file, String id, String field) {
    if (clock != null) {
      require(CLOCK.matcher(clock).matches(), file, id, field + " must be HH:MM");
    }
  }

  private <T> void requireUniqueIds(String file, List<T> values, Function<T, String> idOf) {
    Set<String> seen = new HashSet<>();
    for (T value : values) {
      String id = idOf.apply(value);
      if (id == null || id.isBlank()) {
        problems.add(file + ": entry without id");
      } else if (!seen.add(id)) {
        problems.add(file + ": " + id + ": duplicate id");
      }
    }
  }

  private void require(boolean condition, String file, String id, String problem) {
    if (!condition) {
      problems.add(file + ": " + id + ": " + problem);
    }
  }

  private static <T> List<T> nonNull(List<T> list) {
    return list == null ? List.of() : list;
  }
}
