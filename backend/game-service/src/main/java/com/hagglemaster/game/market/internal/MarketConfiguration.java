package com.hagglemaster.game.market.internal;

import com.hagglemaster.game.content.GameContent;
import com.hagglemaster.game.market.domain.DayGenerator;
import java.security.SecureRandom;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class MarketConfiguration {

  @Bean
  DayGenerator dayGenerator(GameContent content) {
    return new DayGenerator(content);
  }

  @Bean
  SeedSource seedSource() {
    SecureRandom random = new SecureRandom();
    return random::nextLong;
  }

  /** Wall clock for audit timestamps only; game time is the day's own clock. */
  @Bean
  Clock clock() {
    return Clock.systemUTC();
  }
}
