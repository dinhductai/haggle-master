package com.hagglemaster.bff;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

/**
 * Signs the tokens this BFF vouches for, with an RSA key made at startup (ADR-20): guest tokens,
 * and its own service token for game-service's {@code /internal/**}. The key never leaves memory;
 * game-service reads the public half from {@code /internal/jwks.json}. A restart changes the key,
 * which is harmless: a token lives five minutes and is signed again per request.
 */
@Component
public class BffTokens {

  static final String GUEST_PREFIX = "guest:";

  /** Must match game-service's {@code SecurityConfiguration.INTERNAL_SUBJECT}. */
  static final String INTERNAL_SUBJECT = "hagglemaster-bff";

  private final RSAKey key;
  private final NimbusJwtEncoder encoder;
  private final BffProperties properties;
  private final Clock clock;

  public BffTokens(BffProperties properties, Clock clock) {
    this.properties = properties;
    this.clock = clock;
    this.key = generateKey();
    this.encoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(key)));
  }

  /** A token whose {@code sub} is {@code guest:<guestId>}. */
  public String forGuest(UUID guestId) {
    return sign(GUEST_PREFIX + guestId, Map.of());
  }

  /**
   * The BFF itself, allowed to call game-service's {@code /internal/**} (scope {@code internal}).
   */
  public String forInternalCalls() {
    return sign(INTERNAL_SUBJECT, Map.of("scope", "internal"));
  }

  /** The public keys only, as a JWK Set document. */
  public Map<String, Object> publicKeys() {
    return new JWKSet(key.toPublicJWK()).toJSONObject();
  }

  private String sign(String subject, Map<String, Object> extraClaims) {
    Instant now = clock.instant();
    JwtClaimsSet.Builder claims =
        JwtClaimsSet.builder()
            .issuer(properties.issuer())
            .subject(subject)
            .issuedAt(now)
            .expiresAt(now.plus(properties.guestTokenTtl()));
    extraClaims.forEach(claims::claim);
    JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).keyId(key.getKeyID()).build();
    return encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
  }

  private static RSAKey generateKey() {
    try {
      return new RSAKeyGenerator(2048)
          .keyUse(KeyUse.SIGNATURE)
          .keyID(UUID.randomUUID().toString())
          .generate();
    } catch (JOSEException e) {
      throw new IllegalStateException("Cannot generate the BFF signing key", e);
    }
  }
}
