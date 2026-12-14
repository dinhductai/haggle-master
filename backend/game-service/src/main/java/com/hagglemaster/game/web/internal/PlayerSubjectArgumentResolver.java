package com.hagglemaster.game.web.internal;

import com.hagglemaster.game.shared.ErrorCode;
import com.hagglemaster.game.shared.GameException;
import com.hagglemaster.game.web.PlayerSubject;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Optional;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/** Fills {@link PlayerSubject} controller parameters, or refuses with 401 UNAUTHENTICATED. */
class PlayerSubjectArgumentResolver implements HandlerMethodArgumentResolver {

  private final List<SubjectResolver> resolvers;

  PlayerSubjectArgumentResolver(List<SubjectResolver> resolvers) {
    this.resolvers = List.copyOf(resolvers);
  }

  @Override
  public boolean supportsParameter(MethodParameter parameter) {
    return parameter.getParameterType() == PlayerSubject.class;
  }

  @Override
  public PlayerSubject resolveArgument(
      MethodParameter parameter,
      ModelAndViewContainer mavContainer,
      NativeWebRequest webRequest,
      WebDataBinderFactory binderFactory) {
    HttpServletRequest request = webRequest.getNativeRequest(HttpServletRequest.class);
    return resolvers.stream()
        .map(resolver -> resolver.resolve(request))
        .flatMap(Optional::stream)
        .findFirst()
        .orElseThrow(
            () -> new GameException(ErrorCode.UNAUTHENTICATED, "No trusted subject on request"));
  }
}
