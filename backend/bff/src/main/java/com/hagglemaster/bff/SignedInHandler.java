package com.hagglemaster.bff;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

/**
 * Runs once Keycloak has signed the player in. Spring Security has already given the session a new
 * id (session fixation protection), keeping its attributes. This handler shortens the session to
 * the signed-in lifetime, merges the guest's progress into the account, and sends the browser back
 * to the game.
 */
@Component
class SignedInHandler extends SimpleUrlAuthenticationSuccessHandler {

  private final GuestMerge guestMerge;
  private final BffProperties properties;

  SignedInHandler(GuestMerge guestMerge, BffProperties properties) {
    super("/");
    setAlwaysUseDefaultTargetUrl(true);
    this.guestMerge = guestMerge;
    this.properties = properties;
  }

  @Override
  public void onAuthenticationSuccess(
      HttpServletRequest request, HttpServletResponse response, Authentication authentication)
      throws IOException, ServletException {
    HttpSession session = request.getSession();
    session.setMaxInactiveInterval((int) properties.userSessionTtl().toSeconds());
    if (authentication.getPrincipal() instanceof OidcUser user) {
      guestMerge.mergePending(session, user.getSubject());
    }
    super.onAuthenticationSuccess(request, response, authentication);
  }
}
