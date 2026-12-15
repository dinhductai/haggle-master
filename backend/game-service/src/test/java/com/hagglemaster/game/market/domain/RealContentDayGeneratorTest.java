package com.hagglemaster.game.market.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.hagglemaster.game.content.GameContent;
import com.hagglemaster.game.content.internal.ContentLoader;
import com.hagglemaster.game.content.internal.ContentValidator;
import java.nio.file.Path;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/**
 * Generates many days from the real content (outside the repository, see RealContentTest): every
 * price must keep {@code cost ≤ threshold < initialAsk}. Skipped in CI.
 */
@EnabledIfEnvironmentVariable(named = "GAME_CONTENT_DIR", matches = ".+")
class RealContentDayGeneratorTest {

  @Test
  void realContentKeepsThePriceInvariantOverManySeeds() {
    GameContent content =
        ContentValidator.validate(
            new ContentLoader().load(Path.of(System.getenv("GAME_CONTENT_DIR"))));
    DayGenerator generator = new DayGenerator(content);

    long offers =
        LongStream.range(0, 5_000)
            .mapToObj(generator::generate) // throws on a broken invariant
            .mapToLong(day -> day.stalls().stream().mapToLong(s -> s.offers().size()).sum())
            .sum();

    assertThat(offers).isPositive();
  }
}
