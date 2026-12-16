package com.hagglemaster.game.home;

import com.hagglemaster.game.home.domain.HomeJudge;
import com.hagglemaster.game.market.DaySnapshot;
import com.hagglemaster.game.market.MarketEvent;
import com.hagglemaster.game.shared.LineRef;
import com.hagglemaster.game.shared.Money;
import java.util.List;

/**
 * A finished day as mom judged it, with the piggy balance after any savings.
 *
 * @param items mom's list in order, with the day's market price of each item
 */
public record DayResult(
    DaySnapshot day,
    List<HomeJudge.ListItem> items,
    HomeJudge.Judgement judgement,
    LineRef momLine,
    Money piggyBalance,
    List<MarketEvent> events) {

  public DayResult {
    items = List.copyOf(items);
    events = List.copyOf(events);
  }
}
