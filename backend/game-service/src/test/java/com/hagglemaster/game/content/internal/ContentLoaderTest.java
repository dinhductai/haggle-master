package com.hagglemaster.game.content.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hagglemaster.game.content.Complaint;
import com.hagglemaster.game.content.GameContent;
import com.hagglemaster.game.content.Item;
import com.hagglemaster.game.content.Personality;
import com.hagglemaster.game.content.StallLocation;
import com.hagglemaster.game.content.Timeslot;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ContentLoaderTest {

  private final ContentLoader loader = new ContentLoader();

  @Test
  void loadsEveryFileOfTheFixture() {
    GameContent content = loader.load(ContentFixture.SOURCE);

    assertThat(content.items()).extracting(Item::id).contains("beef", "carp", "water-spinach");
    assertThat(content.item("beef")).get().extracting(Item::basePrice).isEqualTo(125_000L);
    assertThat(content.personality(Personality.BRASH).patience()).isEqualTo(2);
    assertThat(content.globals().costFactor()).isEqualTo(0.85);
    assertThat(content.seller("ba-tu"))
        .get()
        .extracting(s -> s.personality())
        .isEqualTo(Personality.BRASH);
    assertThat(content.complaint("market-closing"))
        .get()
        .satisfies(
            c -> {
              assertThat(c.validWhen().timeslot()).containsExactly(Timeslot.AFTERNOON);
              assertThat(c.validWhen().clockAtLeast()).isEqualTo("16:45");
            });
    assertThat(content.complaint("dusty-roadside"))
        .get()
        .extracting(Complaint::appliesTo)
        .isEqualTo(java.util.List.of(Complaint.ANY_ITEM));
    assertThat(content.shopItem("SHARP_EYE")).isPresent();
    assertThat(content.stall("ba-tu-beef"))
        .get()
        .satisfies(s -> assertThat(s.location()).isEqualTo(StallLocation.STREET_SIDE));
    assertThat(content.outcomes().late()).containsExactly("FACE_THE_WALL");
  }

  @Test
  void flattensDialogueKeysPerPersonality() {
    GameContent content = loader.load(ContentFixture.SOURCE);

    assertThat(content.dialogue().lineCounts())
        .containsEntry("seller.callout.BRASH", 2)
        .containsEntry("seller.final.GRUMPY", 1)
        .containsEntry("judge.absurd", 1);
  }

  @Test
  void rejectsUnknownConditionKeyNamingTheFile(@TempDir Path dir) {
    ContentFixture fixture =
        ContentFixture.copyInto(dir)
            .replace("complaints.yaml", "{ weather: [RAINY, HUMID] }", "{ wether: [RAINY] }");

    assertThatThrownBy(() -> loader.load(fixture.directory()))
        .isInstanceOf(InvalidContentException.class)
        .hasMessageContaining("complaints.yaml")
        .hasMessageContaining("wether");
  }

  @Test
  void rejectsUnknownEnumValueNamingTheFile(@TempDir Path dir) {
    ContentFixture fixture =
        ContentFixture.copyInto(dir).replace("items.yaml", "group: FISH", "group: FISHY");

    assertThatThrownBy(() -> loader.load(fixture.directory()))
        .isInstanceOf(InvalidContentException.class)
        .hasMessageContaining("items.yaml")
        .hasMessageContaining("FISHY");
  }

  @Test
  void rejectsMissingDirectory(@TempDir Path dir) {
    assertThatThrownBy(() -> loader.load(dir.resolve("absent")))
        .isInstanceOf(InvalidContentException.class)
        .hasMessageContaining("content directory not found");
  }
}
