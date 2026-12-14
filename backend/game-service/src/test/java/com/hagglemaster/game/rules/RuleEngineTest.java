package com.hagglemaster.game.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hagglemaster.game.content.Complaint;
import com.hagglemaster.game.content.GameContent;
import com.hagglemaster.game.content.StallFlag;
import com.hagglemaster.game.content.StallLocation;
import com.hagglemaster.game.content.Timeslot;
import com.hagglemaster.game.content.Weather;
import com.hagglemaster.game.content.internal.ContentLoader;
import com.hagglemaster.game.content.internal.ContentValidator;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Against the fixture complaints (src/test/resources/content-fixture/complaints.yaml). */
class RuleEngineTest {

  private static final GameContent CONTENT =
      ContentValidator.validate(
          new ContentLoader().load(Path.of("src", "test", "resources", "content-fixture")));

  private final RuleEngine engine = new RuleEngine(CONTENT);
  private final Contexts base = Contexts.neutral();

  @Test
  void eachFixtureComplaintIsValidOnlyInItsSituation() {
    assertValidOnlyWhen("meat-not-fresh", base.at(Timeslot.AFTERNOON, "15:00"));
    assertValidOnlyWhen("dusty-roadside", base.location(StallLocation.STREET_SIDE));
    assertValidOnlyWhen("humid-slimy-meat", base.weather(Weather.HUMID));
    assertValidOnlyWhen("flies-everywhere", base.withFlags(StallFlag.FLIES));
    assertValidOnlyWhen("cheaper-next-door", base.cheaperStall(true));
    assertValidOnlyWhen("rigged-scale", base.withFlags(StallFlag.RIGGED_SCALE));
    assertValidOnlyWhen("first-sale-luck", base.at(Timeslot.MORNING, "06:59"));
  }

  @Test
  void allConditionsMustHold() {
    // market-closing: AFTERNOON and clock >= 16:45
    assertThat(engine.evaluate("market-closing", base.at(Timeslot.AFTERNOON, "16:45").build()))
        .isTrue();
    assertThat(engine.evaluate("market-closing", base.at(Timeslot.AFTERNOON, "16:44").build()))
        .isFalse();
    assertThat(engine.evaluate("market-closing", base.at(Timeslot.MORNING, "16:50").build()))
        .isFalse();
  }

  @Test
  void unknownComplaintIsAProgrammingError() {
    assertThatThrownBy(() -> engine.evaluate("no-such-complaint", base.build()))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void availableComplaintsFollowItemAndSkill() {
    assertThat(ids(engine.availableFor("beef", Set.of())))
        .containsExactly(
            "meat-not-fresh",
            "dusty-roadside",
            "humid-slimy-meat",
            "market-closing",
            "first-sale-luck",
            "flies-everywhere",
            "cheaper-next-door");
    assertThat(ids(engine.availableFor("water-spinach", Set.of())))
        .doesNotContain("meat-not-fresh", "humid-slimy-meat", "rigged-scale")
        .contains("dusty-roadside");
    assertThat(ids(engine.availableFor("beef", Set.of("SHARP_EYE")))).contains("rigged-scale");
  }

  private void assertValidOnlyWhen(String complaintId, Contexts valid) {
    assertThat(engine.evaluate(complaintId, valid.build())).as(complaintId + " valid").isTrue();
    assertThat(engine.evaluate(complaintId, base.build())).as(complaintId + " neutral").isFalse();
  }

  private static List<String> ids(List<Complaint> complaints) {
    return complaints.stream().map(Complaint::id).toList();
  }
}
