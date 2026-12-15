package com.hagglemaster.game.courtroom.domain;

import com.hagglemaster.game.content.Dialogue;
import com.hagglemaster.game.content.Personality;
import com.hagglemaster.game.shared.LineRef;
import com.hagglemaster.game.shared.Money;
import com.hagglemaster.game.shared.SeededRandom;
import java.util.Map;
import java.util.UUID;

/**
 * Picks dialogue lines by seed: the same day, session and step always give the same line. Returns
 * keys and parameters only; the client holds the text.
 */
public final class DialoguePicker {

  private final Map<String, Integer> lineCounts;

  public DialoguePicker(Map<String, Integer> lineCounts) {
    this.lineCounts = Map.copyOf(lineCounts);
  }

  public LineRef greet(Personality personality, Step step) {
    return seller("greet", personality, step, Map.of());
  }

  public Reaction react(
      Outcome outcome,
      SessionStatus status,
      Personality personality,
      Step step,
      Money amount,
      Money ask) {
    if (status == SessionStatus.BANNED) {
      return new Reaction(
          seller("banned", personality, step, Map.of()), judge("banned", step), true, true);
    }
    LineRef sellerLine =
        switch (outcome) {
          case OFFER_ABSURD -> seller("absurd", personality, step, Map.of("amount", amount.vnd()));
          case OFFER_COUNTERED -> seller("counter", personality, step, Map.of("ask", ask.vnd()));
          case OFFER_FINAL -> seller("final", personality, step, Map.of("ask", ask.vnd()));
          case OFFER_ACCEPTED, ACCEPTED_ASK -> seller("sold", personality, step, Map.of());
          case COMPLAINT_VALID ->
              seller("complaintValid", personality, step, Map.of("ask", ask.vnd()));
          case COMPLAINT_INVALID -> seller("complaintInvalid", personality, step, Map.of());
        };
    LineRef judgeLine =
        switch (outcome) {
          case OFFER_ABSURD -> judge("absurd", step);
          case COMPLAINT_INVALID -> judge("complaintInvalid", step);
          default -> null;
        };
    boolean humiliated = outcome.isHumiliating();
    return new Reaction(sellerLine, judgeLine, humiliated, humiliated);
  }

  private LineRef seller(
      String situation, Personality personality, Step step, Map<String, Object> params) {
    return pick(Dialogue.sellerKey(situation, personality), step, "seller", params);
  }

  private LineRef judge(String situation, Step step) {
    return pick("judge." + situation, step, "judge", Map.of());
  }

  private LineRef pick(String base, Step step, String role, Map<String, Object> params) {
    int count = lineCounts.getOrDefault(base, 1);
    return LineRef.pick(base, count, step.random(role), params);
  }

  /** One numbered step of one session on one day: the source of its randomness. */
  public record Step(long daySeed, UUID sessionId, int seq) {

    SeededRandom random(String role) {
      return SeededRandom.forPurpose(daySeed, "session:" + sessionId + ":" + seq + ":" + role);
    }
  }
}
