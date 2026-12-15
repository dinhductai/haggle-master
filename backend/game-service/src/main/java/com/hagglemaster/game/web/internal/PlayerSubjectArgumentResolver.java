package com.hagglemaster.game.web.internal;

import com.hagglemaster.game.shared.ErrorCode;
import com.hagglemaster.game.shared.GameException;
import com.hagglemaster.game.web.CurrentPlayer;
import com.hagglemaster.game.web.CurrentPlayerLookup;
import com.hagglemaster.game.web.PlayerSubject;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * Fills {@link PlayerSubject} and {@link CurrentPlayer} controller parameters, or refuses with 401
 * UNAUTHENTICATED.
 */
class PlayerSubjectArgumentResolver implements HandlerMethodArgumentResolver {

  private final List<SubjectResolver> resolvers;
  private final ObjectProvider<CurrentPlayerLookup> playerLookup;

  PlayerSubjectArgumentResolver(
      List<SubjectResolver> resolvers, ObjectProvider<CurrentPlayerLookup> playerLookup) {
    this.resolvers = List.copyOf(resolvers);
    this.playerLookup = playerLookup;
  }

  @Override
  public boolean supportsParameter(MethodParameter parameter) {
    Class<?> type = parameter.getParameterType();
    return type == PlayerSubject.class || type == CurrentPlayer.class;
  }

  @Override
  public Object resolveArgument(
      MethodParameter parameter,
      ModelAndViewContainer mavContainer,
      NativeWebRequest webRequest,
      WebDataBinderFactory binderFactory) {
    PlayerSubject subject = subject(webRequest.getNativeRequest(HttpServletRequest.class));
    if (parameter.getParameterType() == PlayerSubject.class) {
      return subject;
    }
    return playerLookup.getObject().lookup(subject);
  }

  private PlayerSubject subject(HttpServletRequest request) {
    return resolvers.stream()
        .map(resolver -> resolver.resolve(request))
        .flatMap(Optional::stream)
        .findFirst()
        .orElseThrow(
            () -> new GameException(ErrorCode.UNAUTHENTICATED, "No trusted subject on request"));
  }
}
