package com.hagglemaster.game.content.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.hagglemaster.game.content.GameContent;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/**
 * Validates the real game content, which lives outside this repository. Runs only where {@code
 * GAME_CONTENT_DIR} is set (a developer machine), so CI skips it. Run it before merging any change
 * that touches the content format.
 */
@EnabledIfEnvironmentVariable(named = "GAME_CONTENT_DIR", matches = ".+")
class RealContentTest {

  @Test
  void realContentLoadsAndValidates() {
    Path dir = Path.of(System.getenv("GAME_CONTENT_DIR"));

    GameContent content = ContentValidator.validate(new ContentLoader().load(dir));

    assertThat(content.items()).isNotEmpty();
    assertThat(content.layout().stalls()).isNotEmpty();
  }
}
