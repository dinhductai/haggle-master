package com.hagglemaster.game.market.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.hagglemaster.game.content.GameContent;
import com.hagglemaster.game.content.Item;
import com.hagglemaster.game.content.Personality;
import com.hagglemaster.game.content.StallFlag;
import com.hagglemaster.game.content.Timeslot;
import com.hagglemaster.game.content.Weather;
import com.hagglemaster.game.content.internal.ContentLoader;
import com.hagglemaster.game.content.internal.ContentValidator;
import com.hagglemaster.game.shared.GameClock;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;

/** Against the fixture content; seeds are fixed so failures replay. */
class DayGeneratorTest {

  private static final GameContent CONTENT =
      ContentValidator.validate(
          new ContentLoader().load(Path.of("src", "test", "resources", "content-fixture")));
  private static final List<GeneratedDay> DAYS =
      LongStream.range(0, 2_000).mapToObj(new DayGenerator(CONTENT)::generate).toList();

  private final DayGenerator generator = new DayGenerator(CONTENT);

  @Test
  void sameSeedGivesTheSameDay() {
    assertThat(generator.generate(42)).isEqualTo(generator.generate(42));
    assertThat(generator.generate(42)).isNotEqualTo(generator.generate(43));
  }

  @Test
  void priceInvariantHoldsForEveryStallAndSeed() {
    DAYS.forEach(
        day ->
            day.stalls()
                .forEach(
                    stall ->
                        stall
                            .offers()
                            .values()
                            .forEach(
                                o -> {
                                  assertThat(o.cost()).isLessThanOrEqualTo(o.threshold());
                                  assertThat(o.threshold()).isLessThan(o.initialAsk());
                                })));
  }

  @Test
  void listHasOneMeatFishAndVegThatSomeStallSells() {
    DAYS.forEach(
        day -> {
          assertThat(day.shoppingList())
              .extracting(id -> CONTENT.item(id).orElseThrow().group())
              .containsExactly(Item.Group.MEAT, Item.Group.FISH, Item.Group.VEG);
          day.shoppingList()
              .forEach(
                  id ->
                      assertThat(day.stalls())
                          .anySatisfy(s -> assertThat(s.offers()).containsKey(id)));
        });
  }

  @Test
  void budgetCoversTheListPlusFivePercentInTenThousands() {
    DAYS.forEach(
        day -> {
          long total =
              day.shoppingList().stream().mapToLong(id -> day.marketPrices().get(id).vnd()).sum();
          assertThat(day.budget().vnd() % 10_000).isZero();
          assertThat(day.budget().vnd()).isGreaterThanOrEqualTo(Math.round(total * 1.05));
          assertThat(day.budget().vnd()).isLessThan(Math.round(total * 1.05) + 10_000);
        });
  }

  @Test
  void marketPricesStayWithinTheItemVariance() {
    DAYS.forEach(
        day ->
            CONTENT
                .items()
                .forEach(
                    item -> {
                      long price = day.marketPrices().get(item.id()).vnd();
                      double margin = item.basePrice() * item.variance() + 500;
                      assertThat((double) price)
                          .isBetween(item.basePrice() - margin, item.basePrice() + margin);
                    }));
  }

  @Test
  void timeslotAndWeatherFollowTheDocumentedOdds() {
    Map<Timeslot, Integer> slots = new EnumMap<>(Timeslot.class);
    Map<Weather, Integer> weather = new EnumMap<>(Weather.class);
    DAYS.forEach(
        day -> {
          slots.merge(day.timeslot(), 1, Integer::sum);
          weather.merge(day.weather(), 1, Integer::sum);
        });

    // 2,000 days: expected 1,000 / 1,000 and 1,000 / 500 / 500, with generous slack.
    assertThat(slots.get(Timeslot.MORNING)).isBetween(900, 1_100);
    assertThat(weather.get(Weather.SUNNY)).isBetween(900, 1_100);
    assertThat(weather.get(Weather.RAINY)).isBetween(420, 580);
    assertThat(weather.get(Weather.HUMID)).isBetween(420, 580);
  }

  @Test
  void scheduleAndStartingPositionFollowTheTimeslot() {
    DAYS.forEach(
        day -> {
          GameClock start = day.schedule().start();
          if (day.timeslot() == Timeslot.MORNING) {
            assertThat(start).isEqualTo(GameClock.parse("06:30"));
            assertThat(day.schedule().deadline()).isEqualTo(GameClock.parse("08:30"));
          } else {
            assertThat(start).isEqualTo(GameClock.parse("16:30"));
            assertThat(day.schedule().deadline()).isEqualTo(GameClock.parse("18:30"));
            assertThat(day.schedule().marketCloses()).isEqualTo(GameClock.parse("18:00"));
          }
          assertThat(day.position()).isEqualTo(CONTENT.layout().entrance());
        });
  }

  @Test
  void stallsCarryTheirSellerAndOnlyFlagsTheSellerCanHave() {
    GeneratedDay.DayStall batu =
        DAYS.getFirst().stalls().stream()
            .filter(s -> s.stallId().equals("ba-tu-beef"))
            .findFirst()
            .orElseThrow();
    assertThat(batu.sellerId()).isEqualTo("ba-tu");
    assertThat(batu.personality()).isEqualTo(Personality.BRASH);

    long fliesAtBaTu =
        DAYS.stream()
            .flatMap(d -> d.stalls().stream())
            .filter(s -> s.stallId().equals("ba-tu-beef"))
            .filter(s -> s.flags().contains(StallFlag.FLIES))
            .count();
    assertThat(fliesAtBaTu).isBetween(1_100L, 1_300L); // chance 0.6

    assertThat(DAYS)
        .allSatisfy(
            d ->
                d.stalls().stream()
                    .filter(s -> s.stallId().equals("co-hoa-fish"))
                    .forEach(s -> assertThat(s.flags()).isSubsetOf(StallFlag.CLOUDY_FISH_EYES)));
  }
}
