package com.hagglemaster.game.rules.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.hagglemaster.game.content.StallFlag;
import com.hagglemaster.game.content.StallLocation;
import com.hagglemaster.game.content.Timeslot;
import com.hagglemaster.game.content.Weather;
import com.hagglemaster.game.rules.Contexts;
import com.hagglemaster.game.shared.GameClock;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ConditionsTest {

  private final Contexts base = Contexts.neutral();

  @Test
  void timeslotIn() {
    Condition afternoon = new Conditions.TimeslotIn(Set.of(Timeslot.AFTERNOON));

    assertThat(afternoon.test(base.at(Timeslot.AFTERNOON, "15:00").build())).isTrue();
    assertThat(afternoon.test(base.at(Timeslot.MORNING, "08:00").build())).isFalse();
  }

  @Test
  void weatherInIsAnOrOverTheList() {
    Condition wet = new Conditions.WeatherIn(Set.of(Weather.RAINY, Weather.HUMID));

    assertThat(wet.test(base.weather(Weather.RAINY).build())).isTrue();
    assertThat(wet.test(base.weather(Weather.HUMID).build())).isTrue();
    assertThat(wet.test(base.weather(Weather.SUNNY).build())).isFalse();
  }

  @Test
  void stallLocationIn() {
    Condition roadside = new Conditions.StallLocationIn(Set.of(StallLocation.STREET_SIDE));

    assertThat(roadside.test(base.location(StallLocation.STREET_SIDE).build())).isTrue();
    assertThat(roadside.test(base.location(StallLocation.INDOOR).build())).isFalse();
  }

  @Test
  void stallHasAnyFlag() {
    Condition dirty = new Conditions.StallHasAnyFlag(Set.of(StallFlag.FLIES, StallFlag.WILTED_VEG));

    assertThat(dirty.test(base.withFlags(StallFlag.WILTED_VEG, StallFlag.RIGGED_SCALE).build()))
        .isTrue();
    assertThat(dirty.test(base.withFlags(StallFlag.RIGGED_SCALE).build())).isFalse();
    assertThat(dirty.test(base.withFlags().build())).isFalse();
  }

  @ParameterizedTest(name = "clockAtLeast 16:45 at {0} = {1}")
  @CsvSource({"16:44, false", "16:45, true", "16:46, true"})
  void clockAtLeastIsInclusive(String now, boolean expected) {
    Condition closing = new Conditions.ClockAtLeast(GameClock.parse("16:45"));

    assertThat(closing.test(base.at(Timeslot.AFTERNOON, now).build())).isEqualTo(expected);
  }

  @ParameterizedTest(name = "clockBefore 07:00 at {0} = {1}")
  @CsvSource({"06:59, true", "07:00, false", "07:01, false"})
  void clockBeforeIsExclusive(String now, boolean expected) {
    Condition firstSale = new Conditions.ClockBefore(GameClock.parse("07:00"));

    assertThat(firstSale.test(base.at(Timeslot.MORNING, now).build())).isEqualTo(expected);
  }

  @Test
  void cheaperStallForSameItem() {
    Condition cheaper = new Conditions.CheaperStallForSameItem(true);
    Condition noCheaper = new Conditions.CheaperStallForSameItem(false);

    assertThat(cheaper.test(base.cheaperStall(true).build())).isTrue();
    assertThat(cheaper.test(base.cheaperStall(false).build())).isFalse();
    assertThat(noCheaper.test(base.cheaperStall(false).build())).isTrue();
  }
}
