package com.hagglemaster.game.market.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.hagglemaster.game.content.GameContent;
import com.hagglemaster.game.content.MarketLayout.FloorPoint;
import com.hagglemaster.game.content.internal.ContentLoader;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * Fixture layout: ground and upper floors, stairs from ground x252 to upper x312 (90 px), entrance
 * at ground x8, walking 60 px per minute.
 */
class WalkingTest {

  private static final GameContent CONTENT =
      new ContentLoader().load(Path.of("src", "test", "resources", "content-fixture"));

  private final Walking walking = new Walking(CONTENT.layout());

  @Test
  void sameFloorIsTheHorizontalGap() {
    assertThat(walking.distancePx(ground(8), ground(42))).isEqualTo(34);
    assertThat(walking.distancePx(ground(206), ground(42))).isEqualTo(164);
  }

  @Test
  void otherFloorGoesThroughTheStairs() {
    // 8 -> 252 on ground (244), stairs 90, 312 -> 206 on upper (106)
    assertThat(walking.distancePx(ground(8), upper(206))).isEqualTo(440);
    assertThat(walking.distancePx(upper(206), ground(8))).isEqualTo(440);
  }

  @Test
  void minutesRoundUp() {
    assertThat(walking.minutes(ground(8), ground(8))).isZero();
    assertThat(walking.minutes(ground(8), ground(68))).isEqualTo(1);
    assertThat(walking.minutes(ground(8), ground(69))).isEqualTo(2);
    assertThat(walking.minutes(ground(8), upper(206))).isEqualTo(8); // 440 / 60 = 7.33
  }

  @Test
  void standingPointIsTheStallsStandX() {
    assertThat(Walking.standingPoint(CONTENT.stall("co-hoa-fish").orElseThrow()))
        .isEqualTo(upper(42));
  }

  private static FloorPoint ground(int x) {
    return new FloorPoint("ground", x);
  }

  private static FloorPoint upper(int x) {
    return new FloorPoint("upper", x);
  }
}
