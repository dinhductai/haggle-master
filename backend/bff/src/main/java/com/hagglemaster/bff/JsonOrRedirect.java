package com.hagglemaster.bff;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.web.DefaultRedirectStrategy;
import org.springframework.security.web.RedirectStrategy;

/**
 * A redirect the game can follow itself. The game signs out with {@code fetch} (the CSRF token has
 * to travel in a header), and {@code fetch} cannot follow a redirect to Keycloak, another origin.
 * So a caller that accepts JSON gets {@code 200 {"redirectUrl": ...}} and moves the page there;
 * anyone else gets the usual 302.
 */
class JsonOrRedirect implements RedirectStrategy {

  private final RedirectStrategy redirect = new DefaultRedirectStrategy();

  @Override
  public void sendRedirect(HttpServletRequest request, HttpServletResponse response, String url)
      throws IOException {
    String accept = request.getHeader(HttpHeaders.ACCEPT);
    if (accept == null || !accept.contains(MediaType.APPLICATION_JSON_VALUE)) {
      redirect.sendRedirect(request, response, url);
      return;
    }
    response.setStatus(HttpServletResponse.SC_OK);
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response
        .getOutputStream()
        .write(("{\"redirectUrl\":\"" + jsonEscape(url) + "\"}").getBytes(StandardCharsets.UTF_8));
  }

  private static String jsonEscape(String value) {
    StringBuilder out = new StringBuilder(value.length());
    for (char c : value.toCharArray()) {
      switch (c) {
        case '"' -> out.append("\\\"");
        case '\\' -> out.append("\\\\");
        default -> {
          if (c < 0x20) {
            out.append(String.format("\\u%04x", (int) c));
          } else {
            out.append(c);
          }
        }
      }
    }
    return out.toString();
  }
}
