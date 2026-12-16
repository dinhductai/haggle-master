package com.hagglemaster.game.web.internal;

import com.hagglemaster.game.web.PlayerSubject;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Optional;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * The subject of the JWT the security filter has already verified. Checks again which issuer may
 * vouch for which kind of subject, so a mistake in the validators cannot let a user pose as a guest
 * or the other way round.
 */
@Component
@Order(0)
class JwtSubjectResolver implements SubjectResolver {

  static final String PREFERRED_USERNAME = "preferred_username";

  private final TokenIssuerProperties issuers;

  JwtSubjectResolver(TokenIssuerProperties issuers) {
    this.issuers = issuers;
  }

  @Override
  public Optional<PlayerSubject> resolve(HttpServletRequest request) {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (!(authentication instanceof JwtAuthenticationToken token)) {
      return Optional.empty();
    }
    Jwt jwt = token.getToken();
    String sub = jwt.getSubject();
    String iss = jwt.getClaimAsString(JwtClaimNames.ISS);
    if (sub == null || sub.isBlank() || sub.length() > PlayerSubject.MAX_LENGTH) {
      return Optional.empty();
    }
    boolean guest = sub.startsWith(SecurityConfiguration.GUEST_PREFIX);
    if (guest && issuers.bff().issued(iss)) {
      return Optional.of(new PlayerSubject(sub));
    }
    if (!guest && issuers.keycloak().issued(iss)) {
      return Optional.of(new PlayerSubject(sub, jwt.getClaimAsString(PREFERRED_USERNAME)));
    }
    return Optional.empty();
  }
}
