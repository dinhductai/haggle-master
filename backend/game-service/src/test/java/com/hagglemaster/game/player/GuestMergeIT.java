package com.hagglemaster.game.player;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hagglemaster.game.player.Players.DayRecord;
import com.hagglemaster.game.player.Players.MergeOutcome;
import com.hagglemaster.game.player.Players.Purchase;
import com.hagglemaster.game.shared.ErrorCode;
import com.hagglemaster.game.shared.GameException;
import com.hagglemaster.game.shared.Money;
import com.hagglemaster.game.shared.PlayerId;
import com.hagglemaster.game.web.PlayerSubject;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Merge rules of docs/04-api.md section 6, against a real database. */
@SpringBootTest
@ActiveProfiles("dev-noauth")
@Testcontainers
class GuestMergeIT {

  @Container @ServiceConnection
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7");

  @Autowired private Players players;
  @Autowired private JdbcClient jdbc;

  @Test
  void piggyStatsAndSkillsAddUp() {
    PlayerSubject guest = guest();
    PlayerId guestId = players.register(guest);
    players.recordDay(guestId, new DayRecord(false, Money.of(50_000), 2));
    players.recordDay(guestId, new DayRecord(true, Money.of(10_000), 0));
    players.purchase(guestId, new Purchase("SHARP_EYE", Money.of(20_000), true));
    players.purchase(guestId, new Purchase("CHIPS", Money.of(5_000), false));
    PlayerSubject user = user();
    PlayerId userId = players.register(user);
    players.recordDay(userId, new DayRecord(false, Money.of(30_000), 1));
    players.purchase(userId, new Purchase("SWEET_TALK", Money.of(10_000), true));

    assertThat(players.mergeGuest(guest, user)).isEqualTo(MergeOutcome.MERGED);

    PlayerProfile merged = players.profile(userId);
    assertThat(merged.piggyBalance()).isEqualTo(Money.of(35_000 + 20_000));
    assertThat(merged.skills()).containsExactlyInAnyOrder("SWEET_TALK", "SHARP_EYE");
    assertThat(merged.stats().daysPlayed()).isEqualTo(3);
    assertThat(merged.stats().courtWins()).isEqualTo(3);
    assertThat(merged.stats().punishments()).isEqualTo(1);
    assertThat(merged.stats().bestSavings()).isEqualTo(Money.of(50_000));
    assertThat(snacksBought(userId)).isOne();
    assertThat(players.profile(guestId).piggyBalance()).isEqualTo(Money.ZERO);
    assertThat(mergedInto(guestId)).isEqualTo(userId.value());
  }

  @Test
  void skillOwnedByBothKeepsTheEarlierPurchase() {
    PlayerSubject guest = guest();
    PlayerSubject user = user();
    PlayerId guestId = players.register(guest);
    PlayerId userId = players.register(user);
    players.recordDay(guestId, new DayRecord(false, Money.of(100_000), 0));
    players.recordDay(userId, new DayRecord(false, Money.of(100_000), 0));
    players.purchase(userId, new Purchase("SWEET_TALK", Money.of(10_000), true));
    players.purchase(guestId, new Purchase("SHARP_EYE", Money.of(10_000), true));
    players.purchase(guestId, new Purchase("SWEET_TALK", Money.of(10_000), true));
    players.purchase(userId, new Purchase("SHARP_EYE", Money.of(10_000), true));
    Instant userSweetTalk = acquiredAt(userId, "SWEET_TALK");
    Instant guestSharpEye = acquiredAt(guestId, "SHARP_EYE");

    players.mergeGuest(guest, user);

    assertThat(acquiredAt(userId, "SWEET_TALK")).isEqualTo(userSweetTalk);
    assertThat(acquiredAt(userId, "SHARP_EYE")).isEqualTo(guestSharpEye);
    assertThat(players.profile(userId).skills()).containsExactly("SWEET_TALK", "SHARP_EYE");
  }

  @Test
  void mergingAgainChangesNothing() {
    PlayerSubject guest = guest();
    PlayerId guestId = players.register(guest);
    players.recordDay(guestId, new DayRecord(false, Money.of(40_000), 1));
    PlayerSubject user = user();
    players.mergeGuest(guest, user);
    PlayerProfile before = players.profile(players.register(user));

    assertThat(players.mergeGuest(guest, user)).isEqualTo(MergeOutcome.ALREADY_MERGED);

    assertThat(players.profile(players.register(user))).isEqualTo(before);
  }

  @Test
  void newUserIsCreatedWithTheGuestData() {
    PlayerSubject guest = guest();
    players.recordDay(players.register(guest), new DayRecord(false, Money.of(25_000), 0));
    PlayerSubject user = user();

    players.mergeGuest(guest, user);

    PlayerProfile profile = players.profile(players.register(user));
    assertThat(profile.kind()).isEqualTo(PlayerKind.USER);
    assertThat(profile.piggyBalance()).isEqualTo(Money.of(25_000));
    assertThat(rows(user)).isOne();
  }

  @Test
  void guestThatNeverPlayedLeavesNoTrace() {
    PlayerSubject guest = guest();
    PlayerSubject user = user();

    assertThat(players.mergeGuest(guest, user)).isEqualTo(MergeOutcome.NO_GUEST);

    assertThat(rows(guest)).isZero();
    assertThat(rows(user)).isZero();
  }

  @Test
  void guestMergedIntoAnotherAccountIsRefused() {
    PlayerSubject guest = guest();
    players.recordDay(players.register(guest), new DayRecord(false, Money.of(30_000), 0));
    players.mergeGuest(guest, user());
    PlayerSubject second = user();

    assertThatThrownBy(() -> players.mergeGuest(guest, second))
        .isInstanceOfSatisfying(
            GameException.class,
            e -> assertThat(e.code()).isEqualTo(ErrorCode.GUEST_ALREADY_MERGED));
    assertThat(players.profile(players.register(second)).piggyBalance()).isEqualTo(Money.ZERO);
  }

  @Test
  void subjectsMustBeAGuestAndAUser() {
    assertThatThrownBy(() -> players.mergeGuest(user(), user()))
        .isInstanceOfSatisfying(
            GameException.class, e -> assertThat(e.code()).isEqualTo(ErrorCode.VALIDATION_ERROR));
    assertThatThrownBy(() -> players.mergeGuest(guest(), guest()))
        .isInstanceOfSatisfying(
            GameException.class, e -> assertThat(e.code()).isEqualTo(ErrorCode.VALIDATION_ERROR));
  }

  @Test
  void concurrentMergesMoveTheMoneyOnce() throws Exception {
    PlayerSubject guest = guest();
    players.recordDay(players.register(guest), new DayRecord(false, Money.of(60_000), 0));
    PlayerSubject user = user();
    int threads = 6;
    CountDownLatch start = new CountDownLatch(1);
    Callable<MergeOutcome> merge =
        () -> {
          start.await();
          return players.mergeGuest(guest, user);
        };
    List<MergeOutcome> outcomes;
    try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
      List<Future<MergeOutcome>> futures =
          IntStream.range(0, threads).mapToObj(i -> pool.submit(merge)).toList();
      start.countDown();
      outcomes = futures.stream().map(GuestMergeIT::join).toList();
    }

    assertThat(outcomes).containsOnlyOnce(MergeOutcome.MERGED);
    assertThat(outcomes).filteredOn(o -> o == MergeOutcome.ALREADY_MERGED).hasSize(threads - 1);
    assertThat(players.profile(players.register(user)).piggyBalance()).isEqualTo(Money.of(60_000));
  }

  private long rows(PlayerSubject subject) {
    return jdbc.sql("SELECT count(*) FROM player.players WHERE subject = :s")
        .param("s", subject.value())
        .query(Long.class)
        .single();
  }

  private int snacksBought(PlayerId id) {
    return jdbc.sql("SELECT snacks_bought FROM player.player_stats WHERE player_id = :id")
        .param("id", id.value())
        .query(Integer.class)
        .single();
  }

  private UUID mergedInto(PlayerId id) {
    return jdbc.sql("SELECT merged_into FROM player.players WHERE id = :id")
        .param("id", id.value())
        .query(UUID.class)
        .single();
  }

  private Instant acquiredAt(PlayerId id, String skill) {
    return jdbc.sql(
            "SELECT acquired_at FROM player.player_skills WHERE player_id = :id AND skill_id = :s")
        .param("id", id.value())
        .param("s", skill)
        .query((rs, n) -> rs.getTimestamp(1).toInstant())
        .single();
  }

  private static PlayerSubject guest() {
    return new PlayerSubject("guest:" + UUID.randomUUID());
  }

  private static PlayerSubject user() {
    return new PlayerSubject(UUID.randomUUID().toString());
  }

  private static <T> T join(Future<T> future) {
    try {
      return future.get();
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    } catch (ExecutionException e) {
      throw new IllegalStateException(e.getCause());
    }
  }
}
