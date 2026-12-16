package com.hagglemaster.bff;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.ClientAuthorizationException;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.function.HandlerFilterFunction;
import org.springframework.web.servlet.function.HandlerFunction;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;

/**
 * Attaches who the caller is to a request bound for game-service (docs/02-architecture.md section
 * 4):
 *
 * <ul>
 *   <li>signed in: the user's Keycloak access token, refreshed when it has expired;
 *   <li>otherwise a guest: the session's guest id, created on first sight, in a token signed here.
 * </ul>
 *
 * A signed-in session whose tokens can no longer be refreshed (the Keycloak session ended) is
 * dropped and the request refused with 401 {@code UNAUTHENTICATED}; the next request starts a new
 * guest. Silently going on as a guest would hide the account's progress without a word.
 */
@Component
class CallerIdentity implements HandlerFilterFunction<ServerResponse, ServerResponse> {

  /** Session attribute holding the guest's id, created by the first {@code /api} request. */
  static final String GUEST_ID = "hm.guestId";

  private static final Logger log = LoggerFactory.getLogger(CallerIdentity.class);

  private static final String SIGNED_OUT_BODY =
      """
      {"type":"about:blank","title":"Unauthorized","status":401,"code":"UNAUTHENTICATED",\
      "detail":"The sign-in has ended."}""";

  private final BffTokens tokens;
  private final OAuth2AuthorizedClientManager authorizedClients;
  private final GuestMerge guestMerge;

  CallerIdentity(
      BffTokens tokens, OAuth2AuthorizedClientManager authorizedClients, GuestMerge guestMerge) {
    this.tokens = tokens;
    this.authorizedClients = authorizedClients;
    this.guestMerge = guestMerge;
  }

  @Override
  public ServerResponse filter(ServerRequest request, HandlerFunction<ServerResponse> next)
      throws Exception {
    HttpServletRequest servletRequest = request.servletRequest();
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication instanceof OAuth2AuthenticationToken user) {
      String accessToken = accessToken(user);
      if (accessToken == null) {
        return signedOut(servletRequest);
      }
      guestMerge.mergePending(servletRequest.getSession(), user.getPrincipal().getName());
      return next.handle(withBearer(request, accessToken));
    }
    return next.handle(withBearer(request, tokens.forGuest(guestId(servletRequest.getSession()))));
  }

  private String accessToken(OAuth2AuthenticationToken user) {
    try {
      OAuth2AuthorizedClient client =
          authorizedClients.authorize(
              OAuth2AuthorizeRequest.withClientRegistrationId(
                      user.getAuthorizedClientRegistrationId())
                  .principal(user)
                  .build());
      return client == null ? null : client.getAccessToken().getTokenValue();
    } catch (ClientAuthorizationException e) {
      log.info("Refreshing the access token failed: {}", e.getError().getErrorCode());
      return null;
    }
  }

  private static UUID guestId(HttpSession session) {
    String guestId = (String) session.getAttribute(GUEST_ID);
    if (guestId == null) {
      guestId = UUID.randomUUID().toString();
      session.setAttribute(GUEST_ID, guestId);
    }
    return UUID.fromString(guestId);
  }

  private static ServerRequest withBearer(ServerRequest request, String token) {
    return ServerRequest.from(request).headers(h -> h.setBearerAuth(token)).build();
  }

  private static ServerResponse signedOut(HttpServletRequest request) {
    HttpSession session = request.getSession(false);
    if (session != null) {
      session.invalidate();
    }
    SecurityContextHolder.clearContext();
    return ServerResponse.status(HttpStatus.UNAUTHORIZED)
        .contentType(MediaType.APPLICATION_PROBLEM_JSON)
        .body(SIGNED_OUT_BODY.getBytes(StandardCharsets.UTF_8));
  }
}
