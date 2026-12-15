package com.hagglemaster.game.courtroom.domain;

import com.hagglemaster.game.shared.ErrorCode;
import com.hagglemaster.game.shared.GameException;
import com.hagglemaster.game.shared.Money;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * One haggle over one item at one stall on one day (docs/03-domain-rules.md section 5). Holds the
 * state and its transitions only; prices of the day arrive as {@link Terms}, and the caller turns
 * the result into time spent, purchases and bans.
 *
 * <p>The threshold never rises: only a valid complaint lowers it, never below cost.
 */
public final class CourtSession {

  private static final Money ONE_STEP = Money.of(Money.STEP);

  private final UUID id;
  private final UUID dayId;
  private final String stallId;
  private final String itemId;
  private SessionStatus status;
  private int dignity;
  private Money currentAsk;
  private Money threshold;
  private int counterCount;
  private final Set<String> usedComplaints;
  private Money pricePaid;

  public CourtSession(
      UUID id,
      UUID dayId,
      String stallId,
      String itemId,
      SessionStatus status,
      int dignity,
      Money currentAsk,
      Money threshold,
      int counterCount,
      Set<String> usedComplaints,
      Money pricePaid) {
    this.id = id;
    this.dayId = dayId;
    this.stallId = stallId;
    this.itemId = itemId;
    this.status = status;
    this.dignity = dignity;
    this.currentAsk = currentAsk;
    this.threshold = threshold;
    this.counterCount = counterCount;
    this.usedComplaints = new LinkedHashSet<>(usedComplaints);
    this.pricePaid = pricePaid;
  }

  /** A new session starts at the stall's public ask (reputation markup included). */
  public static CourtSession open(
      UUID id,
      UUID dayId,
      String stallId,
      String itemId,
      Money askPrice,
      Money threshold,
      int dignity) {
    return new CourtSession(
        id,
        dayId,
        stallId,
        itemId,
        SessionStatus.OPEN,
        dignity,
        askPrice,
        threshold,
        0,
        Set.of(),
        null);
  }

  /** Re-entering a paused stall continues where the player left. */
  public void resume() {
    if (status != SessionStatus.PAUSED && status != SessionStatus.OPEN) {
      throw notOpen();
    }
    status = SessionStatus.OPEN;
  }

  public void pause() {
    requireOpen();
    status = SessionStatus.PAUSED;
  }

  /** Haggle with an amount; an amount at or above the ask buys at the ask. */
  public Outcome offer(Money amount, Terms terms) {
    requireOpen();
    if (amount.compareTo(Money.ZERO) <= 0) {
      throw new GameException(ErrorCode.VALIDATION_ERROR, "Offer must be positive");
    }
    if (!amount.isLessThan(currentAsk)) {
      return accept(terms);
    }
    requireCash(amount, terms);
    if (amount.isLessThan(threshold)) {
      loseDignity();
      return Outcome.OFFER_ABSURD;
    }
    double acceptAt = threshold.vnd() + terms.acceptMargin() * terms.marketPrice().vnd();
    if (amount.vnd() >= acceptAt || !amount.isLessThan(currentAsk.minus(ONE_STEP))) {
      buy(amount);
      return Outcome.OFFER_ACCEPTED;
    }
    if (counterCount >= terms.patience()) {
      return Outcome.OFFER_FINAL;
    }
    Money conceded =
        Money.roundUp1000(
            currentAsk.vnd() - (currentAsk.vnd() - amount.vnd()) * terms.concession());
    currentAsk = Money.max(Money.max(conceded, threshold), amount.plus(ONE_STEP));
    counterCount++;
    return Outcome.OFFER_COUNTERED;
  }

  /**
   * Raise a complaint the caller has already judged. Valid: threshold and ask drop. Invalid: one
   * dignity lost. Either way it cannot be raised again.
   */
  public Outcome complain(String complaintId, int dropPercent, boolean valid, Terms terms) {
    requireOpen();
    if (usedComplaints.contains(complaintId)) {
      throw new GameException(
          ErrorCode.COMPLAINT_ALREADY_USED, "Complaint already used: " + complaintId);
    }
    usedComplaints.add(complaintId);
    if (!valid) {
      loseDignity();
      return Outcome.COMPLAINT_INVALID;
    }
    double share = terms.marketPrice().vnd() * dropPercent / 100.0;
    Money drop = Money.max(ONE_STEP, Money.round1000(share * terms.complaintDropFactor()));
    threshold =
        Money.max(terms.cost(), threshold.compareTo(drop) > 0 ? threshold.minus(drop) : Money.ZERO);
    double loweredAsk = Math.max(0, currentAsk.vnd() - share);
    currentAsk = Money.max(threshold, Money.roundUp1000(loweredAsk));
    return Outcome.COMPLAINT_VALID;
  }

  /** Buy at the current ask. */
  public Outcome accept(Terms terms) {
    requireOpen();
    requireCash(currentAsk, terms);
    buy(currentAsk);
    return Outcome.ACCEPTED_ASK;
  }

  private void buy(Money price) {
    pricePaid = price;
    status = SessionStatus.BOUGHT;
  }

  private void loseDignity() {
    dignity--;
    if (dignity <= 0) {
      dignity = 0;
      status = SessionStatus.BANNED;
    }
  }

  private void requireCash(Money price, Terms terms) {
    if (price.isGreaterThan(terms.cashLeft())) {
      throw new GameException(
          ErrorCode.INSUFFICIENT_CASH,
          "Price " + price.vnd() + " exceeds cash left " + terms.cashLeft().vnd());
    }
  }

  private void requireOpen() {
    if (status != SessionStatus.OPEN) {
      throw notOpen();
    }
  }

  private GameException notOpen() {
    return new GameException(ErrorCode.SESSION_NOT_OPEN, "Session is " + status);
  }

  public UUID id() {
    return id;
  }

  public UUID dayId() {
    return dayId;
  }

  public String stallId() {
    return stallId;
  }

  public String itemId() {
    return itemId;
  }

  public SessionStatus status() {
    return status;
  }

  public int dignity() {
    return dignity;
  }

  public Money currentAsk() {
    return currentAsk;
  }

  /** Server-only. */
  public Money threshold() {
    return threshold;
  }

  public int counterCount() {
    return counterCount;
  }

  public Set<String> usedComplaints() {
    return Collections.unmodifiableSet(usedComplaints);
  }

  /** Null until bought. */
  public Money pricePaid() {
    return pricePaid;
  }
}
