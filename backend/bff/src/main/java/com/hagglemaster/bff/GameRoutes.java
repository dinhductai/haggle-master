package com.hagglemaster.bff;

import static org.springframework.cloud.gateway.server.mvc.filter.BeforeFilterFunctions.uri;
import static org.springframework.cloud.gateway.server.mvc.handler.GatewayRouterFunctions.route;
import static org.springframework.cloud.gateway.server.mvc.handler.HandlerFunctions.http;
import static org.springframework.web.servlet.function.RequestPredicates.GET;
import static org.springframework.web.servlet.function.RequestPredicates.path;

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

  private static final String[] BROWSER_ONLY_HEADERS = {
    HttpHeaders.AUTHORIZATION, HttpHeaders.COOKIE, "X-XSRF-TOKEN", "X-Dev-Subject"
  };

  @Bean
  RouterFunction<ServerResponse> gameServiceRoutes(
      BffProperties properties, CallerIdentity callerIdentity) {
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
            .filter(callerIdentity)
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
}
