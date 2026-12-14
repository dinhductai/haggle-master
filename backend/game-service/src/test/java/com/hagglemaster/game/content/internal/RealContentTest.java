package com.hagglemaster.game.content.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.hagglemaster.game.content.GameContent;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Validates the real game content, which lives outside this repository. Runs only where {@code
 * GAME_CONTENT_DIR} is set (a developer machine), so CI skips it. Run it before merging any change
 * that touches the content format or the locale files.
 */
@EnabledIfEnvironmentVariable(named = "GAME_CONTENT_DIR", matches = ".+")
class RealContentTest {

  private final Path dir = Path.of(System.getenv("GAME_CONTENT_DIR"));

  @Test
  void realContentLoadsAndValidates() {
    GameContent content = ContentValidator.validate(new ContentLoader().load(dir));

    assertThat(content.items()).isNotEmpty();
    assertThat(content.layout().stalls()).isNotEmpty();
  }

  @Test
  void bothLocalesCoverEveryIdAndDialogueKey() throws IOException {
    GameContent content = ContentValidator.validate(new ContentLoader().load(dir));

    assertThat(LocaleContract.check(content, locale("vi"), locale("en"))).isEmpty();
  }

  private Map<String, Object> locale(String language) throws IOException {
    try (InputStream in =
        Files.newInputStream(dir.resolve("locales").resolve(language + ".json"))) {
      return JsonMapper.builder()
          .build()
          .readValue(in, new TypeReference<Map<String, Object>>() {});
    }
  }
}
