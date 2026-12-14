package com.hagglemaster.game.content.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.hagglemaster.game.content.GameContent;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The checker itself, on locales generated from the fixture and then broken one way at a time. */
class LocaleContractTest {

  private final GameContent content =
      ContentValidator.validate(new ContentLoader().load(ContentFixture.SOURCE));

  @Test
  void completeLocalesPass() {
    assertThat(LocaleContract.check(content, complete(), complete())).isEmpty();
  }

  @Test
  void reportsMissingKeyPerLocale() {
    Map<String, Object> en = complete();
    en.remove("complaints.rigged-scale");

    assertThat(LocaleContract.check(content, complete(), en))
        .containsExactly("en: complaints.rigged-scale: missing");
  }

  @Test
  void reportsWrongNumberOfDialogueLines() {
    Map<String, Object> vi = complete();
    vi.put("dialogue.seller.callout.BRASH", List.of("only one"));

    assertThat(LocaleContract.check(content, vi, complete()))
        .containsExactly("vi: dialogue.seller.callout.BRASH: has 1 lines, dialogue.yaml says 2");
  }

  @Test
  void reportsDifferentPlaceholders() {
    Map<String, Object> vi = complete();
    vi.put("dialogue.mom.task", List.of("Cầm {budget} ra chợ"));
    Map<String, Object> en = complete();
    en.put("dialogue.mom.task", List.of("Take {money} to the market"));

    assertThat(LocaleContract.check(content, vi, en))
        .containsExactly("dialogue.mom.task: placeholders differ, vi [budget] vs en [money]");
  }

  @Test
  void reportsUnusedKeysAndEmptyText() {
    Map<String, Object> en = complete();
    en.put("items.lobster.name", "Lobster");
    en.put("sellers.ba-tu.name", " ");

    assertThat(LocaleContract.check(content, complete(), en))
        .containsExactlyInAnyOrder(
            "en: items.lobster.name: not used by any content",
            "en: sellers.ba-tu.name: empty text");
  }

  private Map<String, Object> complete() {
    Map<String, Object> locale = new LinkedHashMap<>();
    LocaleContract.expectedKeys(content)
        .forEach(
            (key, expectation) -> {
              if (expectation.lineCount() == null) {
                locale.put(key, "text");
              } else {
                List<String> lines = new ArrayList<>();
                for (int i = 0; i < expectation.lineCount(); i++) {
                  lines.add("line " + i);
                }
                locale.put(key, lines);
              }
            });
    return locale;
  }
}
