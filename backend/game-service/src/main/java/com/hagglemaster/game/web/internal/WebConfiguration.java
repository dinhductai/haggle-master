package com.hagglemaster.game.web.internal;

import com.hagglemaster.game.web.CurrentPlayerLookup;
import io.github.bucket4j.TimeMeter;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(RateLimitProperties.class)
class WebConfiguration implements WebMvcConfigurer {

  private final ObjectProvider<SubjectResolver> subjectResolvers;
  private final ObjectProvider<CurrentPlayerLookup> playerLookup;
  private final RateLimiter rateLimiter;

  WebConfiguration(
      ObjectProvider<SubjectResolver> subjectResolvers,
      ObjectProvider<CurrentPlayerLookup> playerLookup,
      RateLimitProperties rateLimit,
      ObjectProvider<TimeMeter> timeMeter) {
    this.subjectResolvers = subjectResolvers;
    this.playerLookup = playerLookup;
    this.rateLimiter =
        new RateLimiter(rateLimit, timeMeter.getIfAvailable(() -> TimeMeter.SYSTEM_MILLISECONDS));
  }

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry
        .addInterceptor(
            new RateLimitInterceptor(subjectResolvers.orderedStream().toList(), rateLimiter))
        .addPathPatterns("/api/**");
  }

  @Override
  public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
    resolvers.add(
        new PlayerSubjectArgumentResolver(subjectResolvers.orderedStream().toList(), playerLookup));
  }
}
