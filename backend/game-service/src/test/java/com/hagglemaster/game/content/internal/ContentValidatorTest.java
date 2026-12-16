package com.hagglemaster.game.content.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ContentValidatorTest {

  private final ContentLoader loader = new ContentLoader();

  @Test
  void acceptsTheFixture() {
    assertThat(ContentValidator.validate(loader.load(ContentFixture.SOURCE))).isNotNull();
  }

  static Stream<Arguments> brokenContent() {
    return Stream.of(
        broken("items.yaml", "- id: carp", "- id: beef", "items.yaml: beef: duplicate id"),
        broken("items.yaml", "basePrice: 55000", "basePrice: 55500", "carp: basePrice"),
        broken("items.yaml", "group: FISH", "group: DRY", "items.yaml: FISH: no item in group"),
        broken(
            "complaints.yaml",
            "appliesTo: [beef]",
            "appliesTo: [lobster]",
            "complaints.yaml: meat-not-fresh: unknown item 'lobster'"),
        broken(
            "complaints.yaml",
            "dropPercent: 6",
            "dropPercent: 16",
            "complaints.yaml: rigged-scale: dropPercent in 1..15"),
        broken(
            "complaints.yaml",
            "dropPercent: 4\n  - id: dusty-roadside",
            "dropPercent: 0\n  - id: dusty-roadside",
            "meat-not-fresh: dropPercent in 1..15"),
        broken(
            "complaints.yaml",
            "requiresSkill: SHARP_EYE",
            "requiresSkill: CHIPS",
            "rigged-scale: requiresSkill 'CHIPS' is not a skill"),
        broken(
            "complaints.yaml",
            "clockAtLeast: \"16:45\"",
            "clockAtLeast: \"4:45pm\"",
            "market-closing: clockAtLeast must be HH:MM"),
        broken(
            "complaints.yaml",
            "validWhen: { cheaperStallForSameItem: true }",
            "validWhen: {}",
            "cheaper-next-door: validWhen must have at least one condition"),
        broken(
            "sellers.yaml",
            "    thresholdFactor: 0.90",
            "    thresholdFactor: 0.80",
            "sellers.yaml: KIND: thresholdFactor at lowest mood must stay >= costFactor"),
        broken(
            "sellers.yaml",
            "    askMarkup: 1.10",
            "    askMarkup: 0.90",
            "sellers.yaml: GRUMPY: askMarkup > thresholdFactor"),
        broken(
            "sellers.yaml",
            "gossipChance: 0.0 ",
            "gossipChance: 1.10",
            "sellers.yaml: globals.randomEvents: gossipChance in [0, 1]"),
        broken(
            "sellers.yaml",
            "pickpocketAmount: 20000",
            "pickpocketAmount: 20500",
            "pickpocketAmount a non-negative multiple of 1000"),
        broken(
            "sellers.yaml",
            "flagChances: { CLOUDY_FISH_EYES: 0.4 }",
            "flagChances: { CLOUDY_FISH_EYES: 1.4 }",
            "co-hoa: flag chance of CLOUDY_FISH_EYES in [0, 1]"),
        broken(
            "dialogue.yaml",
            "seller.final: { BRASH: 1, KIND: 1, GRUMPY: 1 }",
            "seller.final: { BRASH: 1, KIND: 1 }",
            "dialogue.yaml: seller.final.GRUMPY: missing"),
        broken(
            "dialogue.yaml",
            "judge.banned: 1",
            "judge.banned: 0",
            "judge.banned: needs at least one line"),
        broken(
            "outcomes.yaml", "late: [FACE_THE_WALL]", "late: []", "outcomes.yaml: late: is empty"),
        broken("shop.yaml", "price: 5000", "price: -5000", "CHIPS: price must be positive"),
        broken(
            "market-layout.json",
            "\"sellerId\": \"co-hoa\"",
            "\"sellerId\": \"co-tam\"",
            "market-layout.json: co-hoa-fish: unknown seller"),
        broken(
            "market-layout.json",
            "\"items\": [\"carp\", \"water-spinach\"]",
            "\"items\": [\"water-spinach\"]",
            "market-layout.json: carp: shopping-list item is not sold by any stall"),
        broken(
            "market-layout.json",
            "\"sellerId\": \"co-hoa\",\n      \"floor\": \"upper\",",
            "\"sellerId\": \"co-hoa\",\n      \"floor\": \"attic\",",
            "co-hoa-fish: unknown floor 'attic'"));
  }

  @ParameterizedTest(name = "{0}: {3}")
  @MethodSource("brokenContent")
  void rejectsBrokenContentNamingFileAndId(
      String file, String from, String to, String expectedProblem, @TempDir Path dir) {
    ContentFixture fixture = ContentFixture.copyInto(dir).replace(file, from, to);

    assertThatThrownBy(() -> ContentValidator.validate(loader.load(fixture.directory())))
        .isInstanceOfSatisfying(
            InvalidContentException.class,
            e -> assertThat(e.problems()).anySatisfy(p -> assertThat(p).contains(expectedProblem)));
  }

  @Test
  void reportsEveryProblemAtOnce(@TempDir Path dir) {
    ContentFixture fixture =
        ContentFixture.copyInto(dir)
            .replace("items.yaml", "basePrice: 55000", "basePrice: 55500")
            .replace("shop.yaml", "price: 5000", "price: -5000");

    assertThatThrownBy(() -> ContentValidator.validate(loader.load(fixture.directory())))
        .isInstanceOfSatisfying(
            InvalidContentException.class, e -> assertThat(e.problems()).hasSize(2));
  }

  private static Arguments broken(String file, String from, String to, String expectedProblem) {
    return Arguments.of(file, from, to, expectedProblem);
  }
}
