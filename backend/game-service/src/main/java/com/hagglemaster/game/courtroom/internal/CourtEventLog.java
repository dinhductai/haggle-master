package com.hagglemaster.game.courtroom.internal;

import com.hagglemaster.game.shared.LineRef;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Append-only {@code courtroom.court_events}. Each event keeps the lines shown, so the session view
 * can repeat the seller's last line and a day can be replayed for debugging.
 */
@Component
class CourtEventLog {

  enum Type {
    ENTERED,
    RESUMED,
    PAUSED,
    OFFER,
    COMPLAINT,
    ACCEPT
  }

  private static final JsonMapper JSON = JsonMapper.builder().build();
  static final String SELLER_LINE = "sellerLine";
  static final String JUDGE_LINE = "judgeLine";

  private final JdbcClient jdbc;
  private final Clock clock;

  CourtEventLog(JdbcClient jdbc, Clock clock) {
    this.jdbc = jdbc;
    this.clock = clock;
  }

  /** The number the next event of the session will get; seeds that step's dialogue. */
  int nextSeq(UUID sessionId) {
    return jdbc.sql(
            "SELECT coalesce(max(seq), 0) + 1 FROM courtroom.court_events WHERE session_id = :id")
        .param("id", sessionId)
        .query(Integer.class)
        .single();
  }

  void append(UUID sessionId, int seq, Type type, int gameClock, Map<String, Object> payload) {
    jdbc.sql(
            """
            INSERT INTO courtroom.court_events (session_id, seq, type, payload, clock, created_at)
            VALUES (:id, :seq, :type, CAST(:payload AS jsonb), :clock, :now)
            """)
        .param("id", sessionId)
        .param("seq", seq)
        .param("type", type.name())
        .param("payload", JSON.writeValueAsString(payload))
        .param("clock", gameClock)
        .param("now", Timestamp.from(clock.instant()))
        .update();
  }

  Optional<LineRef> lastSellerLine(UUID sessionId) {
    return jdbc.sql(
            """
            SELECT payload -> 'sellerLine' FROM courtroom.court_events
            WHERE session_id = :id AND payload -> 'sellerLine' IS NOT NULL
            ORDER BY seq DESC LIMIT 1
            """)
        .param("id", sessionId)
        .query(String.class)
        .optional()
        .map(CourtEventLog::lineRef);
  }

  static Map<String, Object> line(LineRef line) {
    Map<String, Object> map = new LinkedHashMap<>();
    map.put("key", line.key());
    map.put("params", line.params());
    return map;
  }

  private static LineRef lineRef(String json) {
    Map<String, Object> map = JSON.readValue(json, new TypeReference<Map<String, Object>>() {});
    @SuppressWarnings("unchecked")
    Map<String, Object> params = (Map<String, Object>) map.getOrDefault("params", Map.of());
    return new LineRef((String) map.get("key"), params);
  }
}
