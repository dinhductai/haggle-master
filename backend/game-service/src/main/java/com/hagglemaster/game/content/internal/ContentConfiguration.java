package com.hagglemaster.game.content.internal;

import com.hagglemaster.game.content.GameContent;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Loads and validates the content once at startup; any problem stops the application. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ContentProperties.class)
class ContentConfiguration {

  private static final Logger log = LoggerFactory.getLogger(ContentConfiguration.class);

  @Bean
  GameContent gameContent(ContentProperties properties) {
    if (properties.dir() == null || properties.dir().toString().isBlank()) {
      throw new InvalidContentException(
          List.of("game.content.dir is not set; point GAME_CONTENT_DIR at the content folder"));
    }
    GameContent content = ContentValidator.validate(new ContentLoader().load(properties.dir()));
    log.info(
        "Loaded game content from {}: {} items, {} complaints, {} stalls",
        properties.dir().toAbsolutePath(),
        content.items().size(),
        content.complaints().size(),
        content.layout().stalls().size());
    return content;
  }
}
