package com.hagglemaster.bff;

import jakarta.servlet.http.HttpSession;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Moves the guest's progress into the account they just signed in to, by calling game-service's
 * {@code POST /internal/players/merge} (docs/04-api.md section 6).
 *
 * <p>The guest id stays in the session until the merge is settled. If game-service is down the
 * player is still signed in, and the next {@code /api} request tries again; the merge is
 * idempotent, so a retry never counts twice. A refusal (4xx, such as {@code GUEST_ALREADY_MERGED})
 * will not change on retry, so the guest id is dropped.
 */
@Component
class GuestMerge {

  private static final Logger log = LoggerFactory.getLogger(GuestMerge.class);

  private final RestClient gameService;
  private final BffTokens tokens;

  GuestMerge(RestClient.Builder builder, BffProperties properties, BffTokens tokens) {
    JdkClientHttpRequestFactory requests =
        new JdkClientHttpRequestFactory(
            HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
    requests.setReadTimeout(Duration.ofSeconds(5));
    this.gameService =
        builder.baseUrl(properties.gameServiceUri().toString()).requestFactory(requests).build();
    this.tokens = tokens;
  }

  /** Merges the session's guest, if any, into the user. Never throws. */
  void mergePending(HttpSession session, String userSubject) {
    String guestId = (String) session.getAttribute(CallerIdentity.GUEST_ID);
    if (guestId == null) {
      return;
    }
    try {
      gameService
          .post()
          .uri("/internal/players/merge")
          .headers(h -> h.setBearerAuth(tokens.forInternalCalls()))
          .contentType(MediaType.APPLICATION_JSON)
          .body(
              Map.of("guestSubject", BffTokens.GUEST_PREFIX + guestId, "userSubject", userSubject))
          .retrieve()
          .toBodilessEntity();
      session.removeAttribute(CallerIdentity.GUEST_ID);
    } catch (HttpClientErrorException e) {
      log.warn("game-service refused to merge guest {}: {}", guestId, e.getStatusCode());
      session.removeAttribute(CallerIdentity.GUEST_ID);
    } catch (RestClientException e) {
      log.warn("Merge of guest {} failed, will retry on the next request", guestId, e);
    }
  }
}
