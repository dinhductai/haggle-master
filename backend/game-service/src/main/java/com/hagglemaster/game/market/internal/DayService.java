package com.hagglemaster.game.market.internal;

import com.hagglemaster.game.market.DaySnapshot;
import com.hagglemaster.game.market.MarketDays;
import com.hagglemaster.game.market.domain.DayGenerator;
import com.hagglemaster.game.shared.PlayerId;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * Starts and reads days. Not transactional itself: when two requests start a day at once, the
 * loser's transaction fails on the one-shopping-day index and rolls back, and this class then reads
 * the winner's day in a fresh transaction.
 */
@Service
class DayService implements MarketDays {

  private final DayStore store;
  private final DayGenerator generator;
  private final SeedSource seeds;

  DayService(DayStore store, DayGenerator generator, SeedSource seeds) {
    this.store = store;
    this.generator = generator;
    this.seeds = seeds;
  }

  @Override
  public Started start(PlayerId playerId) {
    Optional<DaySnapshot> existing = store.current(playerId);
    if (existing.isPresent()) {
      return new Started(existing.get(), false);
    }
    try {
      return new Started(store.create(playerId, generator.generate(seeds.nextSeed())), true);
    } catch (DataIntegrityViolationException concurrentStart) {
      return new Started(
          store
              .current(playerId)
              .orElseThrow(() -> concurrentStart), // not a concurrent start after all
          false);
    }
  }

  @Override
  public Departure finish(PlayerId playerId, UUID dayId) {
    return store.finish(playerId, dayId);
  }

  @Override
  public Optional<DaySnapshot> current(PlayerId playerId) {
    return store.current(playerId);
  }
}
