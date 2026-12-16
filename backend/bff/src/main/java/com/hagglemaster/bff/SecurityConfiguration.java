package com.hagglemaster.bff;

import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientProviderBuilder;
import org.springframework.security.oauth2.client.oidc.web.logout.OidcClientInitiatedLogoutSuccessHandler;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;

/**
 * Sign-in, sign-out and CSRF for the browser (docs/02-architecture.md section 4).
 *
 * <ul>
 *   <li>The browser is identified by its session cookie, so every request that changes data must
 *       carry the CSRF token: cookie {@code XSRF-TOKEN}, which the game reads, echoed in header
 *       {@code X-XSRF-TOKEN}. That includes {@code POST /logout}.
 *   <li>Sign-in is Authorization Code with PKCE against Keycloak. The tokens are kept in the HTTP
 *       session, which lives in Redis: never in the browser, never only in this JVM's memory.
 *   <li>Everyone may play, as a guest or signed in, so no path is restricted here.
 * </ul>
 */
@Configuration(proxyBeanMethods = false)
class SecurityConfiguration {

  static final String REGISTRATION = "keycloak";

  /** Same shape as game-service errors (docs/04-api.md section 7). */
  private static final byte[] FORBIDDEN_BODY =
      """
      {"type":"about:blank","title":"Forbidden","status":403,"code":"FORBIDDEN",\
      "detail":"Missing or invalid CSRF token."}"""
          .getBytes(StandardCharsets.UTF_8);

  @Bean
  SecurityFilterChain bffSecurity(
      HttpSecurity http, ClientRegistrationRepository registrations, SignedInHandler signedIn)
      throws Exception {
    OidcClientInitiatedLogoutSuccessHandler keycloakLogout =
        new OidcClientInitiatedLogoutSuccessHandler(registrations);
    keycloakLogout.setPostLogoutRedirectUri("{baseUrl}/");
    keycloakLogout.setRedirectStrategy(new JsonOrRedirect());

    http.csrf(c -> c.spa())
        .authorizeHttpRequests(a -> a.anyRequest().permitAll())
        .oauth2Login(
            o ->
                o.loginPage("/oauth2/authorization/" + REGISTRATION)
                    .authorizationEndpoint(
                        a ->
                            a.authorizationRequestResolver(
                                new LocaleAuthorizationRequestResolver(registrations)))
                    .successHandler(signedIn)
                    .failureHandler(new SimpleUrlAuthenticationFailureHandler("/?login=failed")))
        .logout(l -> l.logoutSuccessHandler(keycloakLogout))
        .formLogin(AbstractHttpConfigurer::disable)
        .httpBasic(AbstractHttpConfigurer::disable)
        .requestCache(AbstractHttpConfigurer::disable)
        .exceptionHandling(e -> e.accessDeniedHandler(forbidden()));
    return http.build();
  }

  /** Keeps each user's tokens in their own session, so they survive a restart of the BFF. */
  @Bean
  OAuth2AuthorizedClientRepository authorizedClients() {
    return new HttpSessionOAuth2AuthorizedClientRepository();
  }

  /** Hands out the user's access token, refreshing it with the refresh token when it expires. */
  @Bean
  OAuth2AuthorizedClientManager authorizedClientManager(
      ClientRegistrationRepository registrations, OAuth2AuthorizedClientRepository clients) {
    DefaultOAuth2AuthorizedClientManager manager =
        new DefaultOAuth2AuthorizedClientManager(registrations, clients);
    manager.setAuthorizedClientProvider(
        OAuth2AuthorizedClientProviderBuilder.builder().authorizationCode().refreshToken().build());
    return manager;
  }

  private static AccessDeniedHandler forbidden() {
    return (request, response, denied) -> {
      response.setStatus(HttpServletResponse.SC_FORBIDDEN);
      response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
      response.getOutputStream().write(FORBIDDEN_BODY);
    };
  }
}
