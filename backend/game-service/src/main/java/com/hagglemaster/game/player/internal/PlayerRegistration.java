package com.hagglemaster.game.player.internal;

import com.hagglemaster.game.player.PlayerKind;
import com.hagglemaster.game.web.PlayerSubject;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Finds or creates the player row for a subject. Uses {@code INSERT ... ON CONFLICT DO NOTHING} on
 * the unique subject: a concurrent request for the same new subject waits for the first insert,
 * inserts nothing, then reads the committed row. Check-then-insert through JPA would instead fail
 * one of the two requests with a unique violation.
 */
@Component
class PlayerRegistration {

  private final JdbcClient jdbc;

  PlayerRegistration(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  @Transactional
  UUID findOrCreate(PlayerSubject subject) {
    Optional<UUID> existing = findId(subject);
    if (existing.isPresent()) {
      renameIfChanged(existing.get(), subject);
      return existing.get();
    }
    UUID id = UUID.randomUUID();
    int inserted =
        jdbc.sql(
                """
                INSERT INTO player.players (id, subject, kind, display_name, created_at, version)
                VALUES (:id, :subject, :kind, :displayName, now(), 0)
                ON CONFLICT (subject) DO NOTHING
                """)
            .param("id", id)
            .param("subject", subject.value())
            .param("kind", PlayerKind.ofSubject(subject.value()).name())
            .param("displayName", displayName(subject))
            .update();
    if (inserted == 0) {
      return findId(subject)
          .orElseThrow(() -> new IllegalStateException("Player vanished after conflict"));
    }
    jdbc.sql("INSERT INTO player.player_stats (player_id) VALUES (:id)").param("id", id).update();
    return id;
  }

  /**
   * A user may rename themselves in Keycloak; the next request carries the new name. The update
   * touches the row only when the name differs, and bumps the version like any other change.
   */
  private void renameIfChanged(UUID id, PlayerSubject subject) {
    String name = displayName(subject);
    if (name == null) {
      return;
    }
    jdbc.sql(
            """
            UPDATE player.players SET display_name = :name, version = version + 1
            WHERE id = :id AND display_name IS DISTINCT FROM :name
            """)
        .param("id", id)
        .param("name", name)
        .update();
  }

  /** Guests have no display name, whatever the identity layer sends. */
  private static String displayName(PlayerSubject subject) {
    return PlayerKind.ofSubject(subject.value()) == PlayerKind.USER ? subject.displayName() : null;
  }

  private Optional<UUID> findId(PlayerSubject subject) {
    return jdbc.sql("SELECT id FROM player.players WHERE subject = :subject")
        .param("subject", subject.value())
        .query(UUID.class)
        .optional();
  }
}
