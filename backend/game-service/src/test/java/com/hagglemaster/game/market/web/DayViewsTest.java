package com.hagglemaster.game.market.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.hagglemaster.game.content.StallFlag;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DayViewsTest {

  private static final Set<StallFlag> FLAGS = Set.of(StallFlag.RIGGED_SCALE, StallFlag.FLIES);

  @Test
  void riggedScaleIsHiddenWithoutSharpEye() {
    assertThat(DayViews.visibleFlags(FLAGS, Set.of())).containsExactly("FLIES");
  }

  @Test
  void sharpEyeRevealsTheRiggedScale() {
    assertThat(DayViews.visibleFlags(FLAGS, Set.of("SHARP_EYE")))
        .containsExactly("FLIES", "RIGGED_SCALE");
  }
}
