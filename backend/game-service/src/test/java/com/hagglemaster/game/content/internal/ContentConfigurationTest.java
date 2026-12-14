package com.hagglemaster.game.content.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.hagglemaster.game.content.GameContent;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** The application must not start with missing or invalid content. */
class ContentConfigurationTest {

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner().withUserConfiguration(ContentConfiguration.class);

  @Test
  void startsWithValidContent() {
    runner
        .withPropertyValues("game.content.dir=" + ContentFixture.SOURCE)
        .run(context -> assertThat(context).hasNotFailed().hasSingleBean(GameContent.class));
  }

  @Test
  void failsWhenDirectoryIsNotConfigured() {
    runner
        .withPropertyValues("game.content.dir=")
        .run(
            context ->
                assertThat(context)
                    .getFailure()
                    .rootCause()
                    .isInstanceOf(InvalidContentException.class)
                    .hasMessageContaining("GAME_CONTENT_DIR"));
  }

  @Test
  void failsWithInvalidContent(@TempDir Path dir) {
    ContentFixture fixture =
        ContentFixture.copyInto(dir)
            .replace("complaints.yaml", "dropPercent: 6", "dropPercent: 99");

    runner
        .withPropertyValues("game.content.dir=" + fixture.directory())
        .run(
            context ->
                assertThat(context)
                    .getFailure()
                    .rootCause()
                    .isInstanceOf(InvalidContentException.class)
                    .hasMessageContaining("rigged-scale: dropPercent in 1..15"));
  }
}
