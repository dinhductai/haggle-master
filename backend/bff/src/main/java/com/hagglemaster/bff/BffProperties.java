package com.hagglemaster.bff;

import java.net.URI;
import java.time.Duration;
import java.util.Objects;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param issuer the {@code iss} of the tokens this BFF signs; game-service trusts exactly this
 *     value (game.security.bff.issuer)
 * @param gameServiceUri where {@code /api/**} is forwarded
 * @param guestTokenTtl lifetime of a guest token; a new one is signed for every request
 */
@ConfigurationProperties("bff")
public record BffProperties(String issuer, URI gameServiceUri, Duration guestTokenTtl) {

  public BffProperties {
    Objects.requireNonNull(issuer, "bff.issuer");
    Objects.requireNonNull(gameServiceUri, "bff.game-service-uri");
    guestTokenTtl = guestTokenTtl == null ? Duration.ofMinutes(5) : guestTokenTtl;
  }
}
