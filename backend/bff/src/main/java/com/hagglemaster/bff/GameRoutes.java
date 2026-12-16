package com.hagglemaster.bff;

import static org.springframework.cloud.gateway.server.mvc.filter.BeforeFilterFunctions.uri;
import static org.springframework.cloud.gateway.server.mvc.handler.GatewayRouterFunctions.route;
import static org.springframework.cloud.gateway.server.mvc.handler.HandlerFunctions.http;
import static org.springframework.web.servlet.function.RequestPredicates.GET;
import static org.springframework.web.servlet.function.RequestPredicates.path;

import jakarta.servlet.http.HttpSession;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;

/**
 * Forwards {@code /api/**} to game-service (docs/04-api.md). The browser's own credentials never
 * pass: game-service only ever sees the token this BFF attaches.
 */
@Configuration(proxyBeanMethods = false)
class GameRoutes {

  /** Session attribute holding the guest's id, created by the first {@code /api} request. */
  static final String GUEST_ID = "hm.guestId";

  private static final String[] BROWSER_ONLY_HEADERS = {
    HttpHeaders.AUTHORIZATION, HttpHeaders.COOKIE, "X-XSRF-TOKEN", "X-Dev-Subject"
  };

  @Bean
  RouterFunction<ServerResponse> gameServiceRoutes(BffProperties properties, GuestTokens tokens) {
    // Health first: it must neither create a session nor carry an identity.
    RouterFunction<ServerResponse> health =
        route("game-health")
            .route(GET("/api/health"), http())
            .before(uri(properties.gameServiceUri()))
            .before(GameRoutes::withoutBrowserHeaders)
            .build();
    RouterFunction<ServerResponse> api =
        route("game-api")
            .route(path("/api/**"), http())
            .before(uri(properties.gameServiceUri()))
            .before(GameRoutes::withoutBrowserHeaders)
            .before(asGuest(tokens))
            .build();
    return health.and(api);
  }

  static ServerRequest withoutBrowserHeaders(ServerRequest request) {
    return ServerRequest.from(request)
        .headers(
            h -> {
              for (String name : BROWSER_ONLY_HEADERS) {
                h.remove(name);
              }
            })
        .build();
  }

  /** The caller is a guest: create their id on first sight and sign a fresh token for them. */
  static Function<ServerRequest, ServerRequest> asGuest(GuestTokens tokens) {
    return request -> {
      HttpSession session = request.servletRequest().getSession(true);
      String guestId = (String) session.getAttribute(GUEST_ID);
      if (guestId == null) {
        guestId = UUID.randomUUID().toString();
        session.setAttribute(GUEST_ID, guestId);
      }
      String token = tokens.forGuest(UUID.fromString(guestId));
      return ServerRequest.from(request).headers(h -> h.setBearerAuth(token)).build();
    };
  }
}
