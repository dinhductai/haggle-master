package com.hagglemaster.game.home.web;

import com.hagglemaster.game.home.DayResult;
import com.hagglemaster.game.home.Home;
import com.hagglemaster.game.home.domain.HomeJudge;
import com.hagglemaster.game.home.domain.Reason;
import com.hagglemaster.game.market.DaySnapshot;
import com.hagglemaster.game.shared.LineRef;
import com.hagglemaster.game.web.CurrentPlayer;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/** Going home (docs/04-api.md, {@code POST /api/days/{dayId}/go-home}). */
@RestController
class HomeController {

  private final Home home;

  HomeController(Home home) {
    this.home = home;
  }

  record ItemResultView(String itemId, boolean purchased, Long pricePaid, long marketPrice) {}

  record DayResultView(
      String dayId,
      String verdict,
      List<String> reasons,
      String outcome,
      LineRef momLine,
      List<ItemResultView> items,
      long totalMarket,
      long totalPaid,
      long changeToMom,
      long savings,
      int arrival,
      boolean late,
      long piggyBalance,
      long lostToPickpocket,
      List<String> events) {}

  @PostMapping("/api/days/{dayId}/go-home")
  DayResultView goHome(CurrentPlayer player, @PathVariable UUID dayId) {
    return view(home.goHome(player.id(), dayId));
  }

  private static DayResultView view(DayResult result) {
    HomeJudge.Judgement j = result.judgement();
    DaySnapshot day = result.day();
    return new DayResultView(
        day.dayId().toString(),
        j.verdict().name(),
        j.reasons().stream().map(Reason::name).toList(),
        j.outcome(),
        result.momLine(),
        result.items().stream().map(HomeController::item).toList(),
        j.totalMarket().vnd(),
        j.totalPaid().vnd(),
        j.changeToMom().vnd(),
        j.savings().vnd(),
        j.arrival().minutes(),
        j.late(),
        result.piggyBalance().vnd(),
        day.pickpocketLoss().vnd(),
        result.events().stream().map(Enum::name).toList());
  }

  private static ItemResultView item(HomeJudge.ListItem item) {
    return new ItemResultView(
        item.itemId(),
        item.pricePaid() != null,
        item.pricePaid() == null ? null : item.pricePaid().vnd(),
        item.marketPrice().vnd());
  }
}
