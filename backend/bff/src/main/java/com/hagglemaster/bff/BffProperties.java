package com.hagglemaster.bff;

import java.net.URI;
import java.time.Duration;
import java.util.Objects;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param issuer the {@code iss} of the tokens this BFF signs; game-service trusts exactly this
 *     value (game.security.bff.issuer)
 * @param gameServiceUri where {@code /api/**} is forwarded
 * @param guestTokenTtl lifetime of a token the BFF signs; a new one is signed for every request
 * @param userSessionTtl idle lifetime of a signed-in session (a guest session uses the server
 *     default, 30 days)
 */
@ConfigurationProperties("bff")
public record BffProperties(
    String issuer, URI gameServiceUri, Duration guestTokenTtl, Duration userSessionTtl) {

  public BffProperties {
    Objects.requireNonNull(issuer, "bff.issuer");
    Objects.requireNonNull(gameServiceUri, "bff.game-service-uri");
    guestTokenTtl = guestTokenTtl == null ? Duration.ofMinutes(5) : guestTokenTtl;
    userSessionTtl = userSessionTtl == null ? Duration.ofDays(7) : userSessionTtl;
  }
}
