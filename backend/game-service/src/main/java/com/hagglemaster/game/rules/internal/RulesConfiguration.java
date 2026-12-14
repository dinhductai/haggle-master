package com.hagglemaster.game.rules.internal;

import com.hagglemaster.game.content.GameContent;
import com.hagglemaster.game.rules.RuleEngine;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class RulesConfiguration {

  @Bean
  RuleEngine ruleEngine(GameContent content) {
    return new RuleEngine(content);
  }
}
