package com.hagglemaster.game.web.internal;

import com.hagglemaster.game.web.PlayerSubject;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Trusts the {@code X-Dev-Subject} header, so the API can be played with curl before the BFF exists
 * (docs/02-architecture.md). Only in profile {@code dev-noauth}, which {@link DevNoAuthGuard}
 * refuses to combine with {@code prod}. A verified JWT wins over the header.
 */
@Component
@Order(1)
@Profile(DevNoAuthGuard.PROFILE)
class DevHeaderSubjectResolver implements SubjectResolver {

  static final String HEADER = "X-Dev-Subject";

  @Override
  public Optional<PlayerSubject> resolve(HttpServletRequest request) {
    String value = request.getHeader(HEADER);
    if (value == null || value.isBlank() || value.length() > PlayerSubject.MAX_LENGTH) {
      return Optional.empty();
    }
    return Optional.of(new PlayerSubject(value));
  }
}
