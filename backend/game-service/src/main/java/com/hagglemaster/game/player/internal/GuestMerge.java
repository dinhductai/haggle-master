package com.hagglemaster.game.player.internal;

import com.hagglemaster.game.player.PlayerKind;
import com.hagglemaster.game.player.Players.MergeOutcome;
import com.hagglemaster.game.shared.ErrorCode;
import com.hagglemaster.game.shared.GameException;
import com.hagglemaster.game.web.PlayerSubject;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Merges a guest into a user in one transaction, in plain SQL like {@link PlayerRegistration}.
 *
 * <p>Both player rows are locked with {@code SELECT ... FOR UPDATE} in id order, so two merges of
 * the same pair run one after the other and never deadlock: the second sees {@code merged_into} and
 * does nothing. Every changed player row gets a new version, so a purchase or finished day of the
 * same player running alongside fails its optimistic lock instead of overwriting the merge.
 */
@Component
class GuestMerge {

  private final JdbcClient jdbc;
  private final PlayerRegistration registration;

  GuestMerge(JdbcClient jdbc, PlayerRegistration registration) {
    this.jdbc = jdbc;
    this.registration = registration;
  }

  @Transactional
  MergeOutcome merge(PlayerSubject guest, PlayerSubject user) {
    if (PlayerKind.ofSubject(guest.value()) != PlayerKind.GUEST
        || PlayerKind.ofSubject(user.value()) != PlayerKind.USER) {
      throw new GameException(
          ErrorCode.VALIDATION_ERROR, "Merge needs a guest subject and a user subject");
    }
    Optional<UUID> guestId = findId(guest);
    if (guestId.isEmpty()) {
      return MergeOutcome.NO_GUEST;
    }
    UUID userId = registration.findOrCreate(user);
    lockInIdOrder(guestId.get(), userId);

    UUID mergedInto = mergedInto(guestId.get());
    if (userId.equals(mergedInto)) {
      return MergeOutcome.ALREADY_MERGED;
    }
    if (mergedInto != null) {
      throw new GameException(
          ErrorCode.GUEST_ALREADY_MERGED, "Guest was merged into another account");
    }
    moveSkills(guestId.get(), userId);
    addStats(guestId.get(), userId);
    movePiggy(guestId.get(), userId);
    return MergeOutcome.MERGED;
  }

  private void lockInIdOrder(UUID a, UUID b) {
    List<UUID> locked =
        jdbc.sql("SELECT id FROM player.players WHERE id IN (:a, :b) ORDER BY id FOR UPDATE")
            .param("a", a)
            .param("b", b)
            .query(UUID.class)
            .list();
    if (locked.size() != 2) {
      throw new IllegalStateException("Expected two players to merge, found " + locked);
    }
  }

  private UUID mergedInto(UUID guestId) {
    return jdbc.sql("SELECT merged_into FROM player.players WHERE id = :id")
        .param("id", guestId)
        .query(UUID.class)
        .optional()
        .orElse(null);
  }

  /** A skill both own keeps the earlier purchase date. */
  private void moveSkills(UUID guestId, UUID userId) {
    jdbc.sql(
            """
            INSERT INTO player.player_skills (player_id, skill_id, acquired_at)
            SELECT :user, skill_id, acquired_at FROM player.player_skills WHERE player_id = :guest
            ON CONFLICT (player_id, skill_id)
            DO UPDATE SET acquired_at = LEAST(player.player_skills.acquired_at,
                                              EXCLUDED.acquired_at)
            """)
        .param("user", userId)
        .param("guest", guestId)
        .update();
  }

  private void addStats(UUID guestId, UUID userId) {
    jdbc.sql(
            """
            UPDATE player.player_stats u SET
              days_played   = u.days_played + g.days_played,
              court_wins    = u.court_wins + g.court_wins,
              punishments   = u.punishments + g.punishments,
              snacks_bought = u.snacks_bought + g.snacks_bought,
              best_savings  = GREATEST(u.best_savings, g.best_savings)
            FROM player.player_stats g
            WHERE u.player_id = :user AND g.player_id = :guest
            """)
        .param("user", userId)
        .param("guest", guestId)
        .update();
  }

  private void movePiggy(UUID guestId, UUID userId) {
    jdbc.sql(
            """
            UPDATE player.players u
            SET piggy_balance = u.piggy_balance + g.piggy_balance, version = u.version + 1
            FROM player.players g
            WHERE u.id = :user AND g.id = :guest
            """)
        .param("user", userId)
        .param("guest", guestId)
        .update();
    jdbc.sql(
            """
            UPDATE player.players
            SET merged_into = :user, piggy_balance = 0, version = version + 1
            WHERE id = :guest
            """)
        .param("user", userId)
        .param("guest", guestId)
        .update();
  }

  private Optional<UUID> findId(PlayerSubject subject) {
    return jdbc.sql("SELECT id FROM player.players WHERE subject = :subject")
        .param("subject", subject.value())
        .query(UUID.class)
        .optional();
  }
}
