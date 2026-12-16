package com.hagglemaster.game.web.internal;

import com.hagglemaster.game.web.PlayerSubject;
import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationProvider;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.server.resource.authentication.JwtIssuerAuthenticationManagerResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

/**
 * game-service is a resource server: the only identity it trusts is a JWT from one of two issuers
 * (docs/02-architecture.md section 4). Requests without a token pass the filter chain; a controller
 * that needs the caller then refuses with 401 {@code UNAUTHENTICATED}, so public endpoints such as
 * {@code /api/health} need no list here. A token that is present but invalid is refused at once.
 * Only {@code /internal/**} is checked here, because it has no player to resolve.
 *
 * <p>No cookies and no server session: CSRF protection belongs to the BFF, which owns the cookie.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(TokenIssuerProperties.class)
class SecurityConfiguration {

  static final String GUEST_PREFIX = "guest:";
  static final String AUTHORIZED_PARTY = "azp";

  /** {@code sub} of the tokens the BFF signs for itself when it calls {@code /internal/**}. */
  static final String INTERNAL_SUBJECT = "hagglemaster-bff";

  static final String INTERNAL_AUTHORITY = "SCOPE_internal";

  private static final Logger log = LoggerFactory.getLogger(SecurityConfiguration.class);

  @Bean
  SecurityFilterChain apiSecurity(HttpSecurity http, TokenIssuerProperties issuers)
      throws Exception {
    ProblemSecurityResponses responses = new ProblemSecurityResponses();
    http.csrf(AbstractHttpConfigurer::disable)
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .requestCache(AbstractHttpConfigurer::disable)
        .formLogin(AbstractHttpConfigurer::disable)
        .httpBasic(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable)
        .authorizeHttpRequests(
            a ->
                a.requestMatchers("/internal/**")
                    .access(internalCaller(issuers.bff()))
                    .anyRequest()
                    .permitAll())
        .exceptionHandling(
            e -> e.authenticationEntryPoint(responses).accessDeniedHandler(responses));

    Map<String, AuthenticationManager> managers = managers(issuers);
    if (managers.isEmpty()) {
      log.warn("No token issuer configured (game.security.*): every caller is unauthenticated");
    } else {
      http.oauth2ResourceServer(
          o ->
              o.authenticationManagerResolver(
                      new JwtIssuerAuthenticationManagerResolver(managers::get))
                  .authenticationEntryPoint(responses));
    }
    return http.build();
  }

  private static Map<String, AuthenticationManager> managers(TokenIssuerProperties issuers) {
    Map<String, AuthenticationManager> managers = new HashMap<>();
    if (issuers.keycloak().configured()) {
      managers.put(
          issuers.keycloak().issuer(),
          manager(issuers.keycloak(), keycloakRules(issuers.keycloak())));
    }
    if (issuers.bff().configured()) {
      managers.put(issuers.bff().issuer(), manager(issuers.bff(), bffRules()));
    }
    return managers;
  }

  private static AuthenticationManager manager(
      TokenIssuerProperties.Issuer issuer, OAuth2TokenValidator<Jwt> rules) {
    NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(issuer.jwkSetUri()).build();
    decoder.setJwtValidator(
        new DelegatingOAuth2TokenValidator<>(
            JwtValidators.createDefaultWithIssuer(issuer.issuer()), rules));
    return new JwtAuthenticationProvider(decoder)::authenticate;
  }

  /** A Keycloak user can never pose as a guest, and only tokens issued to the BFF client count. */
  static OAuth2TokenValidator<Jwt> keycloakRules(TokenIssuerProperties.Issuer keycloak) {
    OAuth2TokenValidator<Jwt> notGuest =
        new JwtClaimValidator<String>(
            JwtClaimNames.SUB, sub -> validSubject(sub) && !sub.startsWith(GUEST_PREFIX));
    if (keycloak.clientId() == null || keycloak.clientId().isBlank()) {
      return notGuest;
    }
    return new DelegatingOAuth2TokenValidator<>(
        notGuest, new JwtClaimValidator<String>(AUTHORIZED_PARTY, keycloak.clientId()::equals));
  }

  /**
   * The BFF signs guest tokens and its own service token, never a user: signed-in users always come
   * with a Keycloak token.
   */
  static OAuth2TokenValidator<Jwt> bffRules() {
    return new JwtClaimValidator<String>(
        JwtClaimNames.SUB,
        sub -> validSubject(sub) && (sub.startsWith(GUEST_PREFIX) || sub.equals(INTERNAL_SUBJECT)));
  }

  /**
   * {@code /internal/**} needs the BFF's service token with scope {@code internal}. No token gives
   * 401; any other valid token, such as a player's, gives 403.
   */
  static AuthorizationManager<RequestAuthorizationContext> internalCaller(
      TokenIssuerProperties.Issuer bff) {
    return (authentication, context) -> {
      boolean allowed =
          authentication.get() instanceof JwtAuthenticationToken token
              && bff.issued(token.getToken().getClaimAsString(JwtClaimNames.ISS))
              && INTERNAL_SUBJECT.equals(token.getToken().getSubject())
              && token.getAuthorities().stream()
                  .anyMatch(a -> INTERNAL_AUTHORITY.equals(a.getAuthority()));
      return new AuthorizationDecision(allowed);
    };
  }

  private static boolean validSubject(String sub) {
    return sub != null && !sub.isBlank() && sub.length() <= PlayerSubject.MAX_LENGTH;
  }
}
