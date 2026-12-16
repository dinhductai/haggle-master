package com.hagglemaster.bff;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Set;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestCustomizers;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestRedirectFilter;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

/**
 * The standard resolver with PKCE (S256, which the realm requires even for this confidential
 * client), passing the game's language to Keycloak: {@code /oauth2/authorization/keycloak?
 * ui_locales=vi} shows the Keycloak pages in Vietnamese. Any other value is ignored.
 */
class LocaleAuthorizationRequestResolver implements OAuth2AuthorizationRequestResolver {

  static final String UI_LOCALES = "ui_locales";
  private static final Set<String> SUPPORTED = Set.of("vi", "en");

  private final DefaultOAuth2AuthorizationRequestResolver delegate;

  LocaleAuthorizationRequestResolver(ClientRegistrationRepository registrations) {
    delegate =
        new DefaultOAuth2AuthorizationRequestResolver(
            registrations,
            OAuth2AuthorizationRequestRedirectFilter.DEFAULT_AUTHORIZATION_REQUEST_BASE_URI);
    delegate.setAuthorizationRequestCustomizer(OAuth2AuthorizationRequestCustomizers.withPkce());
  }

  @Override
  public OAuth2AuthorizationRequest resolve(HttpServletRequest request) {
    return withLocale(delegate.resolve(request), request);
  }

  @Override
  public OAuth2AuthorizationRequest resolve(
      HttpServletRequest request, String clientRegistrationId) {
    return withLocale(delegate.resolve(request, clientRegistrationId), request);
  }

  private static OAuth2AuthorizationRequest withLocale(
      OAuth2AuthorizationRequest authorization, HttpServletRequest request) {
    String locale = request.getParameter(UI_LOCALES);
    if (authorization == null || locale == null || !SUPPORTED.contains(locale)) {
      return authorization;
    }
    return OAuth2AuthorizationRequest.from(authorization)
        .additionalParameters(p -> p.put(UI_LOCALES, locale))
        .build();
  }
}
