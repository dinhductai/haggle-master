package com.hagglemaster.game.market.domain;

import com.hagglemaster.game.content.MarketLayout.FloorPoint;
import com.hagglemaster.game.content.Personality;
import com.hagglemaster.game.content.StallFlag;
import com.hagglemaster.game.content.StallLocation;
import com.hagglemaster.game.content.Timeslot;
import com.hagglemaster.game.content.Weather;
import com.hagglemaster.game.shared.Money;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Everything decided when a day starts; the same seed always yields an equal value. */
public record GeneratedDay(
    long seed,
    Timeslot timeslot,
    Weather weather,
    DaySchedule schedule,
    List<String> shoppingList,
    Map<String, Money> marketPrices,
    List<DayStall> stalls,
    Money budget,
    FloorPoint position) {

  public GeneratedDay {
    shoppingList = List.copyOf(shoppingList);
    marketPrices = Map.copyOf(marketPrices);
    stalls = List.copyOf(stalls);
  }

  public record DayStall(
      String stallId,
      String sellerId,
      Personality personality,
      StallLocation location,
      Set<StallFlag> flags,
      Map<String, Pricing.Offer> offers) {

    public DayStall {
      flags = Set.copyOf(flags);
      offers = Map.copyOf(offers);
    }
  }
}
