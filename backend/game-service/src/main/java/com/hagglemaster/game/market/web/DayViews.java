package com.hagglemaster.game.market.web;

import com.hagglemaster.game.content.Dialogue;
import com.hagglemaster.game.content.GameContent;
import com.hagglemaster.game.content.StallFlag;
import com.hagglemaster.game.market.DaySnapshot;
import com.hagglemaster.game.market.SessionStatuses;
import com.hagglemaster.game.shared.LineRef;
import com.hagglemaster.game.shared.SeededRandom;
import com.hagglemaster.game.web.CurrentPlayer;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/** Maps a stored day to what the player may see. */
@Component
public class DayViews {

  static final String SHARP_EYE = "SHARP_EYE";

  private final GameContent content;
  private final ObjectProvider<SessionStatuses> sessionStatuses;

  DayViews(GameContent content, ObjectProvider<SessionStatuses> sessionStatuses) {
    this.content = content;
    this.sessionStatuses = sessionStatuses;
  }

  public DayView of(DaySnapshot day, CurrentPlayer player) {
    Map<String, String> statuses =
        sessionStatuses.stream().findFirst().map(s -> s.forDay(day.dayId())).orElse(Map.of());
    return new DayView(
        day.dayId().toString(),
        day.number(),
        day.status().name(),
        day.timeslot().name(),
        day.weather().name(),
        day.clock().minutes(),
        day.deadline().minutes(),
        day.budget().vnd(),
        day.cashLeft().vnd(),
        day.position(),
        day.shoppingList().stream()
            .map(
                entry ->
                    new DayView.ShoppingItemView(
                        entry.itemId(),
                        entry.pricePaid() == null
                            ? null
                            : new DayView.PurchaseView(
                                entry.purchasedStallId(), entry.pricePaid().vnd())))
            .toList(),
        day.stalls().stream().map(stall -> stall(day, stall, player, statuses)).toList());
  }

  private DayView.StallView stall(
      DaySnapshot day,
      DaySnapshot.Stall stall,
      CurrentPlayer player,
      Map<String, String> statuses) {
    return new DayView.StallView(
        stall.stallId(),
        stall.sellerId(),
        stall.location().name(),
        visibleFlags(stall.flags(), player.skills()),
        stall.banned(),
        stall.offers().stream()
            .map(
                o ->
                    new DayView.StallItemView(
                        o.itemId(),
                        o.askPrice().vnd(),
                        statuses.get(SessionStatuses.key(stall.stallId(), o.itemId()))))
            .toList(),
        callout(day, stall));
  }

  /** A rigged scale only shows to a player with a sharp eye. */
  static List<String> visibleFlags(Set<StallFlag> flags, Set<String> skills) {
    return flags.stream()
        .filter(flag -> flag != StallFlag.RIGGED_SCALE || skills.contains(SHARP_EYE))
        .sorted()
        .map(Enum::name)
        .toList();
  }

  /** The seller advertises the first of their items on mom's list, else their first item. */
  private LineRef callout(DaySnapshot day, DaySnapshot.Stall stall) {
    List<String> list = day.shoppingList().stream().map(DaySnapshot.ShoppingEntry::itemId).toList();
    DaySnapshot.Offer offer =
        stall.offers().stream()
            .filter(o -> list.contains(o.itemId()))
            .findFirst()
            .orElse(stall.offers().getFirst());
    String base = Dialogue.sellerKey("callout", stall.personality());
    int count = content.dialogue().lineCounts().getOrDefault(base, 1);
    return LineRef.pick(
        base,
        count,
        SeededRandom.forPurpose(day.seed(), "stall:" + stall.stallId() + ":callout"),
        Map.of("item", offer.itemId(), "ask", offer.askPrice().vnd()));
  }
}
