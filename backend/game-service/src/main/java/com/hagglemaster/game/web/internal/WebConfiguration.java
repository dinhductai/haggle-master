package com.hagglemaster.game.web.internal;

import com.hagglemaster.game.web.CurrentPlayerLookup;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
class WebConfiguration implements WebMvcConfigurer {

  private final ObjectProvider<SubjectResolver> subjectResolvers;
  private final ObjectProvider<CurrentPlayerLookup> playerLookup;

  WebConfiguration(
      ObjectProvider<SubjectResolver> subjectResolvers,
      ObjectProvider<CurrentPlayerLookup> playerLookup) {
    this.subjectResolvers = subjectResolvers;
    this.playerLookup = playerLookup;
  }

  @Override
  public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
    resolvers.add(
        new PlayerSubjectArgumentResolver(subjectResolvers.orderedStream().toList(), playerLookup));
  }
}
