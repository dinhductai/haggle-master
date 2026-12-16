package com.hagglemaster.game.courtroom.internal;

import com.hagglemaster.game.content.Complaint;
import com.hagglemaster.game.content.GameContent;
import com.hagglemaster.game.content.SellerCatalog;
import com.hagglemaster.game.courtroom.CourtState;
import com.hagglemaster.game.courtroom.Courtroom;
import com.hagglemaster.game.courtroom.domain.CourtSession;
import com.hagglemaster.game.courtroom.domain.DialoguePicker;
import com.hagglemaster.game.courtroom.domain.Outcome;
import com.hagglemaster.game.courtroom.domain.Reaction;
import com.hagglemaster.game.courtroom.domain.SessionStatus;
import com.hagglemaster.game.courtroom.domain.Terms;
import com.hagglemaster.game.market.DaySnapshot;
import com.hagglemaster.game.market.MarketActions;
import com.hagglemaster.game.market.MarketEvent;
import com.hagglemaster.game.rules.EvaluationContext;
import com.hagglemaster.game.rules.RuleEngine;
import com.hagglemaster.game.shared.ErrorCode;
import com.hagglemaster.game.shared.GameException;
import com.hagglemaster.game.shared.LineRef;
import com.hagglemaster.game.shared.Money;
import com.hagglemaster.game.web.CurrentPlayer;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Courtroom use cases. Each request is one transaction: the session, the day (through {@link
 * MarketActions}) and the event log change together or not at all.
 */
@Service
@Transactional
class CourtService implements Courtroom {

  /** Haggling, complaining and accepting each take a minute. */
  static final int ACTION_MINUTES = 1;

  static final String SWEET_TALK = "SWEET_TALK";

  private final CourtSessionRepository sessions;
  private final CourtEventLog events;
  private final MarketActions market;
  private final RuleEngine rules;
  private final GameContent content;
  private final DialoguePicker dialogue;
  private final Clock clock;

  CourtService(
      CourtSessionRepository sessions,
      CourtEventLog events,
      MarketActions market,
      RuleEngine rules,
      GameContent content,
      Clock clock) {
    this.sessions = sessions;
    this.events = events;
    this.market = market;
    this.rules = rules;
    this.content = content;
    this.dialogue = new DialoguePicker(content.dialogue().lineCounts());
    this.clock = clock;
  }

  @Override
  public CourtState enter(CurrentPlayer player, UUID dayId, String stallId, String itemId) {
    DaySnapshot day = market.day(player.id(), dayId);
    day.requireShopping();
    DaySnapshot.Stall stall = stall(day, stallId);
    DaySnapshot.ShoppingEntry entry =
        day.shoppingList().stream()
            .filter(e -> e.itemId().equals(itemId))
            .findFirst()
            .orElseThrow(
                () -> new GameException(ErrorCode.ITEM_NOT_ON_LIST, "Not on the list: " + itemId));
    if (entry.pricePaid() != null) {
      throw new GameException(ErrorCode.ITEM_ALREADY_BOUGHT, "Already bought: " + itemId);
    }
    DaySnapshot.Offer offer = offer(stall, itemId);
    if (stall.banned()) {
      throw new GameException(ErrorCode.STALL_BANNED, "Banned from " + stallId);
    }
    Optional<CourtSessionEntity> existing =
        sessions.findByDayIdAndStallIdAndItemId(dayId, stallId, itemId);
    if (existing.isPresent() && existing.get().status() == SessionStatus.OPEN) {
      return state(existing.get().toDomain(), day, player, null, null);
    }
    pauseOpenSessions(day);

    CourtSession session;
    CourtEventLog.Type type;
    CourtSessionEntity entity;
    if (existing.isPresent()) {
      entity = existing.get();
      session = entity.toDomain();
      session.resume();
      type = CourtEventLog.Type.RESUMED;
    } else {
      session =
          CourtSession.open(
              UUID.randomUUID(),
              dayId,
              stallId,
              itemId,
              offer.askPrice(),
              offer.threshold(),
              content.globals().dignityPerSession());
      entity = null;
      type = CourtEventLog.Type.ENTERED;
    }
    MarketActions.Arrival arrival = market.walkTo(dayId, stallId);
    day = arrival.day();
    save(entity, session);
    int seq = events.nextSeq(session.id());
    LineRef greet =
        dialogue.greet(stall.personality(), new DialoguePicker.Step(day.seed(), session.id(), seq));
    events.append(
        session.id(),
        seq,
        type,
        day.clock().minutes(),
        Map.of(CourtEventLog.SELLER_LINE, CourtEventLog.line(greet)));
    return state(session, day, player, null, null, arrival.events());
  }

  @Override
  @Transactional(readOnly = true)
  public CourtState get(CurrentPlayer player, UUID sessionId) {
    CourtSessionEntity entity = ownSession(player, sessionId);
    return state(entity.toDomain(), dayOf(player, entity), player, null, null);
  }

  @Override
  public CourtState offer(CurrentPlayer player, UUID sessionId, long amount) {
    if (amount <= 0 || amount % Money.STEP != 0) {
      throw new GameException(
          ErrorCode.VALIDATION_ERROR, "Amount must be a positive multiple of 1000");
    }
    Money offered = Money.of(amount);
    return act(
        player,
        sessionId,
        CourtEventLog.Type.OFFER,
        Map.of("amount", amount),
        offered,
        (session, ctx) -> session.offer(offered, ctx.terms()));
  }

  @Override
  public CourtState complain(CurrentPlayer player, UUID sessionId, String complaintId) {
    return act(
        player,
        sessionId,
        CourtEventLog.Type.COMPLAINT,
        Map.of("complaintId", complaintId),
        null,
        (session, ctx) -> {
          Complaint complaint =
              rules.availableFor(session.itemId(), player.skills()).stream()
                  .filter(c -> c.id().equals(complaintId))
                  .findFirst()
                  .orElseThrow(
                      () ->
                          new GameException(
                              ErrorCode.COMPLAINT_NOT_AVAILABLE,
                              "Not available here: " + complaintId));
          boolean valid = rules.evaluate(complaintId, ctx.evaluation());
          return session.complain(complaintId, complaint.dropPercent(), valid, ctx.terms());
        });
  }

  @Override
  public CourtState accept(CurrentPlayer player, UUID sessionId) {
    return act(
        player,
        sessionId,
        CourtEventLog.Type.ACCEPT,
        Map.of(),
        null,
        (session, ctx) -> session.accept(ctx.terms()));
  }

  @Override
  public DaySnapshot leave(CurrentPlayer player, UUID sessionId) {
    CourtSessionEntity entity = ownSession(player, sessionId);
    CourtSession session = entity.toDomain();
    session.pause();
    save(entity, session);
    DaySnapshot day = dayOf(player, entity);
    events.append(
        session.id(),
        events.nextSeq(session.id()),
        CourtEventLog.Type.PAUSED,
        day.clock().minutes(),
        Map.of());
    return day;
  }

  /** Everything an action needs to be judged. */
  private record ActionContext(Terms terms, EvaluationContext evaluation) {}

  @FunctionalInterface
  private interface Action {
    Outcome apply(CourtSession session, ActionContext context);
  }

  private CourtState act(
      CurrentPlayer player,
      UUID sessionId,
      CourtEventLog.Type type,
      Map<String, Object> input,
      Money amount,
      Action action) {
    CourtSessionEntity entity = ownSession(player, sessionId);
    DaySnapshot day = dayOf(player, entity);
    day.requireShopping();
    CourtSession session = entity.toDomain();
    DaySnapshot.Stall stall = stall(day, session.stallId());
    ActionContext context = context(day, stall, session, player);

    Outcome outcome = action.apply(session, context);

    day = market.spendMinutes(day.dayId(), ACTION_MINUTES);
    if (session.status() == SessionStatus.BOUGHT) {
      market.recordPurchase(day.dayId(), session.stallId(), session.itemId(), session.pricePaid());
    } else if (session.status() == SessionStatus.BANNED) {
      market.banStall(day.dayId(), session.stallId(), session.itemId());
    }
    save(entity, session);
    day = market.day(player.id(), day.dayId());

    int seq = events.nextSeq(session.id());
    Reaction reaction =
        dialogue.react(
            outcome,
            session.status(),
            stall.personality(),
            new DialoguePicker.Step(day.seed(), session.id(), seq),
            amount == null ? session.currentAsk() : amount,
            session.currentAsk());
    Map<String, Object> payload = new LinkedHashMap<>(input);
    payload.put("outcome", outcome.name());
    payload.put("status", session.status().name());
    payload.put("dignity", session.dignity());
    payload.put("currentAsk", session.currentAsk().vnd());
    payload.put(CourtEventLog.SELLER_LINE, CourtEventLog.line(reaction.sellerLine()));
    if (reaction.judgeLine() != null) {
      payload.put(CourtEventLog.JUDGE_LINE, CourtEventLog.line(reaction.judgeLine()));
    }
    events.append(session.id(), seq, type, day.clock().minutes(), payload);
    return state(session, day, player, outcome, reaction);
  }

  private ActionContext context(
      DaySnapshot day, DaySnapshot.Stall stall, CourtSession session, CurrentPlayer player) {
    DaySnapshot.Offer offer = offer(stall, session.itemId());
    SellerCatalog.PersonalityParams params = content.personality(stall.personality());
    double sweetTalk = player.hasSkill(SWEET_TALK) ? content.globals().sweetTalkBonus() : 1.0;
    Terms terms =
        new Terms(
            offer.marketPrice(),
            offer.cost(),
            params.concession(),
            params.acceptMargin(),
            params.patience(),
            params.complaintDropFactor() * sweetTalk,
            day.cashLeft());
    EvaluationContext evaluation =
        new EvaluationContext(
            day.timeslot(),
            day.weather(),
            day.clock(),
            stall.location(),
            stall.flags(),
            cheaperStallExists(day, session));
    return new ActionContext(terms, evaluation);
  }

  /** Another open-for-business stall sells the item for less than this session now asks. */
  private boolean cheaperStallExists(DaySnapshot day, CourtSession session) {
    Map<String, CourtSessionEntity> byStall =
        sessions.findByDayId(day.dayId()).stream()
            .filter(s -> s.itemId().equals(session.itemId()))
            .collect(Collectors.toMap(CourtSessionEntity::stallId, Function.identity()));
    return day.stalls().stream()
        .filter(s -> !s.stallId().equals(session.stallId()) && !s.banned())
        .flatMap(
            s ->
                s.offers().stream()
                    .filter(o -> o.itemId().equals(session.itemId()))
                    .map(
                        o ->
                            byStall.containsKey(s.stallId())
                                ? byStall.get(s.stallId()).toDomain().currentAsk()
                                : o.askPrice()))
        .anyMatch(ask -> ask.isLessThan(session.currentAsk()));
  }

  private void pauseOpenSessions(DaySnapshot day) {
    for (CourtSessionEntity open : sessions.findByDayIdAndStatus(day.dayId(), SessionStatus.OPEN)) {
      CourtSession session = open.toDomain();
      session.pause();
      open.update(session, clock.instant());
      sessions.saveAndFlush(open); // before any insert: one open session per day
      events.append(
          session.id(),
          events.nextSeq(session.id()),
          CourtEventLog.Type.PAUSED,
          day.clock().minutes(),
          Map.of());
    }
  }

  private void save(CourtSessionEntity entity, CourtSession session) {
    if (entity == null) {
      sessions.saveAndFlush(CourtSessionEntity.create(session, clock.instant()));
    } else {
      entity.update(session, clock.instant());
      sessions.saveAndFlush(entity);
    }
  }

  private CourtState state(
      CourtSession session,
      DaySnapshot day,
      CurrentPlayer player,
      Outcome outcome,
      Reaction reaction) {
    return state(session, day, player, outcome, reaction, List.of());
  }

  private CourtState state(
      CourtSession session,
      DaySnapshot day,
      CurrentPlayer player,
      Outcome outcome,
      Reaction reaction,
      List<MarketEvent> marketEvents) {
    List<CourtState.ComplaintOption> complaints =
        rules.availableFor(session.itemId(), player.skills()).stream()
            .map(
                c ->
                    new CourtState.ComplaintOption(
                        c.id(), session.usedComplaints().contains(c.id())))
            .toList();
    LineRef last =
        reaction != null ? reaction.sellerLine() : events.lastSellerLine(session.id()).orElse(null);
    return new CourtState(
        session,
        day,
        stall(day, session.stallId()).sellerId(),
        complaints,
        last,
        outcome,
        reaction,
        marketEvents);
  }

  private CourtSessionEntity ownSession(CurrentPlayer player, UUID sessionId) {
    CourtSessionEntity entity =
        sessions.findById(sessionId).orElseThrow(() -> sessionNotFound(sessionId));
    dayOf(player, entity);
    return entity;
  }

  /** Someone else's session is reported as missing, not as forbidden. */
  private DaySnapshot dayOf(CurrentPlayer player, CourtSessionEntity entity) {
    try {
      return market.day(player.id(), entity.dayId());
    } catch (GameException e) {
      if (e.code() == ErrorCode.DAY_NOT_FOUND) {
        throw sessionNotFound(entity.toDomain().id());
      }
      throw e;
    }
  }

  private static GameException sessionNotFound(UUID sessionId) {
    return new GameException(ErrorCode.SESSION_NOT_FOUND, "No such session " + sessionId);
  }

  private static DaySnapshot.Stall stall(DaySnapshot day, String stallId) {
    return day.stalls().stream()
        .filter(s -> s.stallId().equals(stallId))
        .findFirst()
        .orElseThrow(
            () -> new GameException(ErrorCode.STALL_NOT_FOUND, "No such stall " + stallId));
  }

  private static DaySnapshot.Offer offer(DaySnapshot.Stall stall, String itemId) {
    return stall.offers().stream()
        .filter(o -> o.itemId().equals(itemId))
        .findFirst()
        .orElseThrow(
            () ->
                new GameException(
                    ErrorCode.VALIDATION_ERROR, stall.stallId() + " does not sell " + itemId));
  }
}
