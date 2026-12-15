package com.hagglemaster.game.courtroom.web;

import com.hagglemaster.game.courtroom.CourtState;
import com.hagglemaster.game.courtroom.Courtroom;
import com.hagglemaster.game.market.web.DayView;
import com.hagglemaster.game.market.web.DayViews;
import com.hagglemaster.game.web.CurrentPlayer;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** The courtroom (docs/04-api.md section 4). */
@RestController
class CourtController {

  private final Courtroom courtroom;
  private final DayViews dayViews;

  CourtController(Courtroom courtroom, DayViews dayViews) {
    this.courtroom = courtroom;
    this.dayViews = dayViews;
  }

  record EnterRequest(@NotBlank String itemId) {}

  record OfferRequest(@Positive long amount) {}

  record ComplaintRequest(@NotBlank String complaintId) {}

  @PostMapping("/api/days/{dayId}/stalls/{stallId}/enter")
  CourtViews.CourtSessionView enter(
      CurrentPlayer player,
      @PathVariable UUID dayId,
      @PathVariable String stallId,
      @Valid @RequestBody EnterRequest request) {
    return CourtViews.session(courtroom.enter(player, dayId, stallId, request.itemId()));
  }

  @GetMapping("/api/court-sessions/{sessionId}")
  CourtViews.CourtSessionView session(CurrentPlayer player, @PathVariable UUID sessionId) {
    return CourtViews.session(courtroom.get(player, sessionId));
  }

  @PostMapping("/api/court-sessions/{sessionId}/offers")
  CourtViews.CourtActionResult offer(
      CurrentPlayer player,
      @PathVariable UUID sessionId,
      @Valid @RequestBody OfferRequest request) {
    return result(courtroom.offer(player, sessionId, request.amount()));
  }

  @PostMapping("/api/court-sessions/{sessionId}/complaints")
  CourtViews.CourtActionResult complain(
      CurrentPlayer player,
      @PathVariable UUID sessionId,
      @Valid @RequestBody ComplaintRequest request) {
    return result(courtroom.complain(player, sessionId, request.complaintId()));
  }

  @PostMapping("/api/court-sessions/{sessionId}/accept")
  CourtViews.CourtActionResult accept(CurrentPlayer player, @PathVariable UUID sessionId) {
    return result(courtroom.accept(player, sessionId));
  }

  @PostMapping("/api/court-sessions/{sessionId}/leave")
  DayView leave(CurrentPlayer player, @PathVariable UUID sessionId) {
    return dayViews.of(courtroom.leave(player, sessionId), player);
  }

  private static CourtViews.CourtActionResult result(CourtState state) {
    return CourtViews.action(state);
  }
}
