package com.hagglemaster.game.courtroom.web;

import com.hagglemaster.game.courtroom.CourtState;
import com.hagglemaster.game.courtroom.domain.CourtSession;
import com.hagglemaster.game.courtroom.domain.Reaction;
import com.hagglemaster.game.shared.LineRef;
import java.util.List;

/**
 * Response bodies of docs/04-api.md section 4. Built from public facts only: the current ask, never
 * the threshold or cost.
 */
final class CourtViews {

  private CourtViews() {}

  record CourtSessionView(
      String sessionId,
      String dayId,
      String stallId,
      String sellerId,
      String itemId,
      String status,
      int dignity,
      long currentAsk,
      List<ComplaintView> complaints,
      int clock,
      int deadline,
      long cashLeft,
      LineRef lastSellerLine,
      List<String> events) {}

  record ComplaintView(String id, boolean used) {}

  record ReactionView(
      LineRef sellerLine, LineRef judgeLine, boolean catsLaugh, boolean heartLost) {}

  record PurchaseView(String itemId, String stallId, long pricePaid) {}

  record CourtActionResult(
      String outcome, ReactionView reaction, PurchaseView purchase, CourtSessionView session) {}

  static CourtSessionView session(CourtState state) {
    CourtSession s = state.session();
    return new CourtSessionView(
        s.id().toString(),
        s.dayId().toString(),
        s.stallId(),
        state.sellerId(),
        s.itemId(),
        s.status().name(),
        s.dignity(),
        s.currentAsk().vnd(),
        state.complaints().stream().map(c -> new ComplaintView(c.id(), c.used())).toList(),
        state.day().clock().minutes(),
        state.day().deadline().minutes(),
        state.day().cashLeft().vnd(),
        state.lastSellerLine(),
        state.events().stream().map(Enum::name).toList());
  }

  static CourtActionResult action(CourtState state) {
    Reaction r = state.reaction();
    CourtSession s = state.session();
    PurchaseView purchase =
        s.pricePaid() == null
            ? null
            : new PurchaseView(s.itemId(), s.stallId(), s.pricePaid().vnd());
    return new CourtActionResult(
        state.outcome().name(),
        new ReactionView(r.sellerLine(), r.judgeLine(), r.catsLaugh(), r.heartLost()),
        purchase,
        session(state));
  }
}
