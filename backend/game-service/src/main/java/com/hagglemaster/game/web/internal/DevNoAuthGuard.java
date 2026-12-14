package com.hagglemaster.game.web.internal;

import java.util.Arrays;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;

/**
 * Stops the application when {@code dev-noauth} is active together with {@code prod}: in production
 * any caller could otherwise pick their identity with a header.
 */
@Configuration(proxyBeanMethods = false)
@Profile(DevNoAuthGuard.PROFILE)
class DevNoAuthGuard {

  static final String PROFILE = "dev-noauth";
  static final String PROD = "prod";

  DevNoAuthGuard(Environment environment) {
    if (Arrays.asList(environment.getActiveProfiles()).contains(PROD)) {
      throw new IllegalStateException(
          "Profile '"
              + PROFILE
              + "' trusts a request header for identity and must never run"
              + " with '"
              + PROD
              + "'");
    }
  }
}
