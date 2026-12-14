package com.hagglemaster.game.rules.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.hagglemaster.game.content.Complaint;
import com.hagglemaster.game.content.StallFlag;
import com.hagglemaster.game.content.StallLocation;
import com.hagglemaster.game.content.Timeslot;
import com.hagglemaster.game.content.Weather;
import com.hagglemaster.game.shared.GameClock;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ConditionRegistryTest {

  @Test
  void compilesEverySetKeyIntoItsCondition() {
    Complaint.Conditions all =
        new Complaint.Conditions(
            List.of(Timeslot.AFTERNOON),
            List.of(Weather.RAINY),
            List.of(StallLocation.STREET_SIDE),
            List.of(StallFlag.FLIES),
            "16:45",
            "17:30",
            true);

    assertThat(ConditionRegistry.compile(all))
        .containsExactly(
            new Conditions.TimeslotIn(Set.of(Timeslot.AFTERNOON)),
            new Conditions.WeatherIn(Set.of(Weather.RAINY)),
            new Conditions.StallLocationIn(Set.of(StallLocation.STREET_SIDE)),
            new Conditions.StallHasAnyFlag(Set.of(StallFlag.FLIES)),
            new Conditions.ClockAtLeast(GameClock.parse("16:45")),
            new Conditions.ClockBefore(GameClock.parse("17:30")),
            new Conditions.CheaperStallForSameItem(true));
  }

  @Test
  void skipsUnsetKeys() {
    Complaint.Conditions onlyWeather =
        new Complaint.Conditions(null, List.of(Weather.HUMID), null, null, null, null, null);

    assertThat(ConditionRegistry.compile(onlyWeather))
        .containsExactly(new Conditions.WeatherIn(Set.of(Weather.HUMID)));
    assertThat(ConditionRegistry.compile(null)).isEmpty();
  }
}
