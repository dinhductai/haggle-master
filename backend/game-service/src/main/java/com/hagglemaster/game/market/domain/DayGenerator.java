package com.hagglemaster.game.market.domain;

import com.hagglemaster.game.content.GameContent;
import com.hagglemaster.game.content.Item;
import com.hagglemaster.game.content.MarketLayout;
import com.hagglemaster.game.content.SellerCatalog;
import com.hagglemaster.game.content.StallFlag;
import com.hagglemaster.game.content.Timeslot;
import com.hagglemaster.game.content.Weather;
import com.hagglemaster.game.shared.Money;
import com.hagglemaster.game.shared.SeededRandom;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Builds a day from a seed (docs/03-domain-rules.md section 3). Pure: no clock, no database, no
 * shared random state. Each decision draws from its own stream ({@code "weather"}, {@code
 * "price:beef"}, {@code "stall:ba-tu-beef:mood:beef"}...), so adding a stall never changes the
 * weather of an existing seed.
 */
public final class DayGenerator {

  private static final double SUNNY = 0.50;
  private static final double RAINY = 0.25;

  private final GameContent content;

  public DayGenerator(GameContent content) {
    this.content = content;
  }

  public GeneratedDay generate(long seed) {
    Timeslot timeslot =
        SeededRandom.forPurpose(seed, "timeslot").chance(0.5)
            ? Timeslot.MORNING
            : Timeslot.AFTERNOON;
    Weather weather = weather(SeededRandom.forPurpose(seed, "weather").uniform(0, 1));
    List<String> shoppingList = shoppingList(seed);
    Map<String, Money> marketPrices = marketPrices(seed);
    List<GeneratedDay.DayStall> stalls = new ArrayList<>();
    for (MarketLayout.Stall stall : content.layout().stalls()) {
      stalls.add(stall(seed, stall, marketPrices));
    }
    long listTotal = shoppingList.stream().mapToLong(id -> marketPrices.get(id).vnd()).sum();
    return new GeneratedDay(
        seed,
        timeslot,
        weather,
        DaySchedule.of(timeslot),
        shoppingList,
        marketPrices,
        stalls,
        Pricing.budget(listTotal),
        content.layout().entrance());
  }

  private static Weather weather(double roll) {
    if (roll < SUNNY) {
      return Weather.SUNNY;
    }
    return roll < SUNNY + RAINY ? Weather.RAINY : Weather.HUMID;
  }

  /** One item each of MEAT, FISH and VEG, in that order. */
  private List<String> shoppingList(long seed) {
    List<String> list = new ArrayList<>();
    for (Item.Group group : Item.Group.values()) {
      if (group.onShoppingList()) {
        List<Item> candidates =
            content.items().stream().filter(item -> item.group() == group).toList();
        list.add(SeededRandom.forPurpose(seed, "list:" + group).pick(candidates).id());
      }
    }
    return list;
  }

  private Map<String, Money> marketPrices(long seed) {
    Map<String, Money> prices = new TreeMap<>();
    for (Item item : content.items()) {
      double deviation =
          item.variance() == 0
              ? 0
              : SeededRandom.forPurpose(seed, "price:" + item.id())
                  .uniform(-item.variance(), item.variance());
      prices.put(item.id(), Pricing.marketPrice(item.basePrice(), deviation));
    }
    return prices;
  }

  private GeneratedDay.DayStall stall(
      long seed, MarketLayout.Stall stall, Map<String, Money> marketPrices) {
    SellerCatalog.Seller seller =
        content
            .seller(stall.sellerId())
            .orElseThrow(() -> new IllegalStateException("Unknown seller " + stall.sellerId()));
    SellerCatalog.PersonalityParams params = content.personality(seller.personality());
    SellerCatalog.Globals globals = content.globals();

    Set<StallFlag> flags = EnumSet.noneOf(StallFlag.class);
    for (StallFlag flag : StallFlag.values()) {
      Double chance = seller.flagChances() == null ? null : seller.flagChances().get(flag);
      if (chance != null
          && SeededRandom.forPurpose(seed, "stall:" + stall.id() + ":flag:" + flag)
              .chance(chance)) {
        flags.add(flag);
      }
    }

    Map<String, Pricing.Offer> offers = new LinkedHashMap<>();
    for (String itemId : stall.items()) {
      double mood =
          globals.moodRange() == 0
              ? 0
              : SeededRandom.forPurpose(seed, "stall:" + stall.id() + ":mood:" + itemId)
                  .uniform(-globals.moodRange(), globals.moodRange());
      offers.put(itemId, Pricing.offer(marketPrices.get(itemId), params, globals, mood));
    }
    return new GeneratedDay.DayStall(
        stall.id(), seller.id(), seller.personality(), stall.location(), flags, offers);
  }
}
