package com.hagglemaster.game.player;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hagglemaster.game.shared.PlayerId;
import com.hagglemaster.game.web.CurrentPlayer;
import com.hagglemaster.game.web.CurrentPlayerLookup;
import com.hagglemaster.game.web.PlayerSubject;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest
@ActiveProfiles("dev-noauth")
@AutoConfigureMockMvc
@Testcontainers
class PlayerIT {

  @Container @ServiceConnection
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7");

  @Autowired private Players players;
  @Autowired private MockMvc mockMvc;
  @Autowired private JdbcClient jdbc;
  @Autowired private CurrentPlayerLookup lookup;

  @Test
  void sameSubjectIsTheSamePlayer() {
    PlayerSubject subject = guest();

    assertThat(players.register(subject)).isEqualTo(players.register(subject));
    assertThat(rowsFor(subject)).isOne();
  }

  @Test
  void concurrentFirstRequestsCreateOnePlayer() throws Exception {
    PlayerSubject subject = guest();
    int threads = 8;
    CountDownLatch start = new CountDownLatch(1);
    Callable<PlayerId> register =
        () -> {
          start.await();
          return players.register(subject);
        };
    List<PlayerId> ids;
    try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
      List<Future<PlayerId>> futures =
          IntStream.range(0, threads).mapToObj(i -> pool.submit(register)).toList();
      start.countDown();
      ids = futures.stream().map(PlayerIT::join).toList();
    }

    assertThat(ids).hasSize(threads).containsOnly(ids.getFirst());
    assertThat(rowsFor(subject)).isOne();
  }

  @Test
  void newGuestStartsEmpty() {
    PlayerProfile profile = players.profile(players.register(guest()));

    assertThat(profile.kind()).isEqualTo(PlayerKind.GUEST);
    assertThat(profile.displayName()).isNull();
    assertThat(profile.guestTag()).isBetween(1000, 9999);
    assertThat(profile.piggyBalance().vnd()).isZero();
    assertThat(profile.skills()).isEmpty();
    assertThat(profile.stats()).isEqualTo(new PlayerProfile.Stats(0, 0, 0, profile.piggyBalance()));
  }

  @Test
  void meReturnsThePlayerViewAndIsStableAcrossCalls() throws Exception {
    String subject = guest().value();

    String first =
        mockMvc
            .perform(get("/api/me").header("X-Dev-Subject", subject))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.kind").value("GUEST"))
            .andExpect(jsonPath("$.displayName").doesNotExist())
            .andExpect(jsonPath("$.guestTag").isNumber())
            .andExpect(jsonPath("$.piggyBalance").value(0))
            .andExpect(jsonPath("$.skills").isEmpty())
            .andExpect(jsonPath("$.stats.daysPlayed").value(0))
            .andExpect(jsonPath("$.stats.bestSavings").value(0))
            .andReturn()
            .getResponse()
            .getContentAsString();

    String second =
        mockMvc
            .perform(get("/api/me").header("X-Dev-Subject", subject))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();

    assertThat(second).isEqualTo(first);
  }

  @Test
  void meWithoutSubjectIsUnauthenticated() throws Exception {
    mockMvc
        .perform(get("/api/me"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
  }

  @Test
  void keycloakSubjectIsAUser() {
    PlayerProfile profile =
        players.profile(players.register(new PlayerSubject(UUID.randomUUID().toString())));

    assertThat(profile.kind()).isEqualTo(PlayerKind.USER);
    assertThat(profile.guestTag()).isNull();
  }

  @Test
  void lookupGivesTheCurrentPlayerWithSkills() {
    PlayerSubject subject = guest();
    PlayerId id = players.register(subject);
    jdbc.sql(
            "INSERT INTO player.player_skills (player_id, skill_id, acquired_at)"
                + " VALUES (:id, 'SHARP_EYE', now())")
        .param("id", id.value())
        .update();

    CurrentPlayer current = lookup.lookup(subject);

    assertThat(current.id()).isEqualTo(id);
    assertThat(current.skills()).containsExactly("SHARP_EYE");
  }

  private long rowsFor(PlayerSubject subject) {
    return jdbc.sql("SELECT count(*) FROM player.players WHERE subject = :s")
        .param("s", subject.value())
        .query(Long.class)
        .single();
  }

  private static PlayerSubject guest() {
    return new PlayerSubject("guest:" + UUID.randomUUID());
  }

  private static <T> T join(Future<T> future) {
    try {
      return future.get();
    } catch (Exception e) {
      throw new AssertionError(e);
    }
  }
}
