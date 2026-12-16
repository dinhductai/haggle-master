package com.hagglemaster.game.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.hagglemaster.game.content.Complaint;
import com.hagglemaster.game.content.GameContent;
import com.hagglemaster.game.content.StallFlag;
import com.hagglemaster.game.content.StallLocation;
import com.hagglemaster.game.content.Timeslot;
import com.hagglemaster.game.content.Weather;
import com.hagglemaster.game.content.internal.ContentLoader;
import com.hagglemaster.game.content.internal.ContentValidator;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/**
 * Pins down when each complaint of the real content (outside this repository) is right. Every
 * complaint needs a case here: one situation where it holds, and one close situation where it does
 * not. Runs only where {@code GAME_CONTENT_DIR} is set, like {@code RealContentTest}.
 */
@EnabledIfEnvironmentVariable(named = "GAME_CONTENT_DIR", matches = ".+")
class RealComplaintsTest {

  private static GameContent content;
  private static RuleEngine engine;

  private final Contexts base = Contexts.neutral();

  @BeforeAll
  static void load() {
    content =
        ContentValidator.validate(
            new ContentLoader().load(Path.of(System.getenv("GAME_CONTENT_DIR"))));
    engine = new RuleEngine(content);
  }

  /** Complaint id to {holds, does not hold}. */
  private Map<String, Contexts[]> cases() {
    Map<String, Contexts[]> cases = new LinkedHashMap<>();
    cases.put("meat-not-fresh", pair(base.at(Timeslot.AFTERNOON, "17:00"), base));
    cases.put("dusty-roadside", pair(base.location(StallLocation.STREET_SIDE), base));
    cases.put("humid-slimy-meat", pair(base.weather(Weather.HUMID), base));
    cases.put(
        "market-closing",
        pair(base.at(Timeslot.AFTERNOON, "16:45"), base.at(Timeslot.AFTERNOON, "16:44")));
    cases.put(
        "first-sale-luck",
        pair(base.at(Timeslot.MORNING, "06:59"), base.at(Timeslot.MORNING, "07:00")));
    cases.put("flies-everywhere", pair(base.withFlags(StallFlag.FLIES), base));
    cases.put("cheaper-next-door", pair(base.cheaperStall(true), base));
    cases.put(
        "cloudy-fish-eyes",
        pair(base.withFlags(StallFlag.CLOUDY_FISH_EYES), base.withFlags(StallFlag.FLIES)));
    cases.put("wilted-veg", pair(base.withFlags(StallFlag.WILTED_VEG), base));
    cases.put(
        "sun-wilted-veg",
        pair(
            base.at(Timeslot.AFTERNOON, "17:00"),
            base.at(Timeslot.AFTERNOON, "17:00").weather(Weather.RAINY)));
    cases.put("rigged-scale", pair(base.withFlags(StallFlag.RIGGED_SCALE), base));
    cases.put("rain-no-customers", pair(base.weather(Weather.RAINY), base.weather(Weather.HUMID)));
    cases.put(
        "afternoon-sun-meat",
        pair(base.at(Timeslot.AFTERNOON, "17:00"), base.at(Timeslot.MORNING, "07:30")));
    cases.put("rain-bruised-veg", pair(base.weather(Weather.RAINY), base.weather(Weather.HUMID)));
    return cases;
  }

  @Test
  void everyComplaintHasACase() {
    assertThat(cases().keySet())
        .containsExactlyInAnyOrderElementsOf(
            content.complaints().stream().map(Complaint::id).toList());
  }

  @Test
  void eachComplaintHoldsOnlyInItsSituation() {
    cases()
        .forEach(
            (id, pair) -> {
              assertThat(engine.evaluate(id, pair[0].build())).as(id + " holds").isTrue();
              assertThat(engine.evaluate(id, pair[1].build())).as(id + " does not hold").isFalse();
            });
  }

  @Test
  void thereAreAtLeastTwelveComplaints() {
    assertThat(content.complaints()).hasSizeGreaterThanOrEqualTo(12);
  }

  private static Contexts[] pair(Contexts holds, Contexts doesNotHold) {
    return new Contexts[] {holds, doesNotHold};
  }
}
