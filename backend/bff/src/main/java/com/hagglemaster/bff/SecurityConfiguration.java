package com.hagglemaster.bff;

import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;

/**
 * The browser is identified by its session cookie, so every request that changes data must carry
 * the CSRF token (docs/02-architecture.md, CSRF section): cookie {@code XSRF-TOKEN}, which the game
 * reads, echoed in header {@code X-XSRF-TOKEN}. Everyone may play, so nothing else is restricted
 * here yet; sign-in comes in F3-05.
 */
@Configuration(proxyBeanMethods = false)
class SecurityConfiguration {

  /** Same shape as game-service errors (docs/04-api.md section 7). */
  private static final byte[] FORBIDDEN_BODY =
      """
      {"type":"about:blank","title":"Forbidden","status":403,"code":"FORBIDDEN",\
      "detail":"Missing or invalid CSRF token."}"""
          .getBytes(StandardCharsets.UTF_8);

  @Bean
  SecurityFilterChain bffSecurity(HttpSecurity http) throws Exception {
    http.csrf(c -> c.spa())
        .authorizeHttpRequests(a -> a.anyRequest().permitAll())
        .formLogin(AbstractHttpConfigurer::disable)
        .httpBasic(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable)
        .requestCache(AbstractHttpConfigurer::disable)
        .exceptionHandling(e -> e.accessDeniedHandler(forbidden()));
    return http.build();
  }

  private static AccessDeniedHandler forbidden() {
    return (request, response, denied) -> {
      response.setStatus(HttpServletResponse.SC_FORBIDDEN);
      response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
      response.getOutputStream().write(FORBIDDEN_BODY);
    };
  }
}
