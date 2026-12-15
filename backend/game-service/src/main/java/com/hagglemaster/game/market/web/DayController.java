package com.hagglemaster.game.market.web;

import com.hagglemaster.game.content.GameContent;
import com.hagglemaster.game.market.DaySnapshot;
import com.hagglemaster.game.market.MarketDays;
import com.hagglemaster.game.shared.ErrorCode;
import com.hagglemaster.game.shared.GameException;
import com.hagglemaster.game.web.CurrentPlayer;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Days (docs/04-api.md section 3). */
@RestController
@RequestMapping("/api/days")
class DayController {

  private final MarketDays days;
  private final DayViews views;

  DayController(MarketDays days, GameContent content) {
    this.days = days;
    this.views = new DayViews(content);
  }

  /** 201 with a new day, or 200 with the day already in progress. */
  @PostMapping
  ResponseEntity<DayView> start(CurrentPlayer player) {
    MarketDays.Started started = days.start(player.id());
    HttpStatus status = started.created() ? HttpStatus.CREATED : HttpStatus.OK;
    return ResponseEntity.status(status).body(views.of(started.day(), player));
  }

  @GetMapping("/current")
  DayView current(CurrentPlayer player) {
    DaySnapshot day =
        days.current(player.id())
            .orElseThrow(() -> new GameException(ErrorCode.DAY_NOT_FOUND, "No day in progress"));
    return views.of(day, player);
  }
}
