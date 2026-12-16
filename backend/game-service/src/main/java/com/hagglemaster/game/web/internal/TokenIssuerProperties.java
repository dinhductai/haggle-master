package com.hagglemaster.game.web.internal;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The two token issuers game-service trusts (docs/02-architecture.md section 4). The issuer is the
 * {@code iss} claim the token carries; the JWK set URI is where game-service fetches the signing
 * keys, which inside Docker is a different host from the public issuer.
 *
 * @param keycloak access tokens of signed-in users, relayed by the BFF
 * @param bff short-lived guest tokens the BFF signs itself
 */
@ConfigurationProperties("game.security")
record TokenIssuerProperties(Issuer keycloak, Issuer bff) {

  TokenIssuerProperties {
    keycloak = keycloak == null ? Issuer.NONE : keycloak;
    bff = bff == null ? Issuer.NONE : bff;
  }

  /**
   * @param clientId when set, the {@code azp} claim must equal it, so a token Keycloak issued to
   *     another client of the realm is refused
   */
  record Issuer(String issuer, String jwkSetUri, String clientId) {

    static final Issuer NONE = new Issuer(null, null, null);

    boolean configured() {
      return issuer != null && !issuer.isBlank() && jwkSetUri != null && !jwkSetUri.isBlank();
    }

    boolean issued(String iss) {
      return configured() && issuer.equals(iss);
    }
  }
}
