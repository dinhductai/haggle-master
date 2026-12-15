package com.hagglemaster.game.web.internal;

import com.hagglemaster.game.shared.ErrorCode;
import com.hagglemaster.game.shared.GameException;
import com.hagglemaster.game.web.PlayerSubject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Limits game actions (POST) per player to {@code game.rate-limit.actions-per-second}; reads are
 * free. Requests without a subject pass through and fail later as {@code UNAUTHENTICATED}.
 */
class RateLimitInterceptor implements HandlerInterceptor {

  private final List<SubjectResolver> resolvers;
  private final RateLimiter limiter;

  RateLimitInterceptor(List<SubjectResolver> resolvers, RateLimiter limiter) {
    this.resolvers = List.copyOf(resolvers);
    this.limiter = limiter;
  }

  @Override
  public boolean preHandle(
      HttpServletRequest request, HttpServletResponse response, Object handler) {
    if (!HttpMethod.POST.matches(request.getMethod())) {
      return true;
    }
    Optional<PlayerSubject> subject =
        resolvers.stream()
            .map(resolver -> resolver.resolve(request))
            .flatMap(Optional::stream)
            .findFirst();
    if (subject.isPresent() && !limiter.tryAcquire(subject.get().value())) {
      response.setHeader("Retry-After", "1");
      throw new GameException(ErrorCode.RATE_LIMITED, "Too many actions");
    }
    return true;
  }
}
