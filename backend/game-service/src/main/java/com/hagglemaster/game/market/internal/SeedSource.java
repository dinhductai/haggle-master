package com.hagglemaster.game.market.internal;

/** Where a new day's seed comes from; tests replace it to replay a known day. */
@FunctionalInterface
interface SeedSource {

  long nextSeed();
}
