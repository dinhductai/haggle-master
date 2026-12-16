package com.hagglemaster.game.market.domain;

import com.hagglemaster.game.content.SellerCatalog.RandomEventOdds;
import com.hagglemaster.game.shared.GameClock;
import com.hagglemaster.game.shared.Money;
import com.hagglemaster.game.shared.SeededRandom;

/**
 * The neighbour who stops the player for a chat, and the pickpocket on the stairs
 * (docs/03-domain-rules.md section 5). Pure: each walk draws from its own seeded stream, named by
 * the event, the departure minute and the destination, so the same day replays the same events.
 */
public final class RandomEvents {

  private final RandomEventOdds odds;

  public RandomEvents(RandomEventOdds odds) {
    this.odds = odds;
  }

  /**
   * @param daySeed the day's seed
   * @param walk where the player is going and when they set off
   * @param today what already happened today; each event happens at most once a day
   * @param cashLeft money in the player's pocket before the walk
   */
  public Outcome roll(long daySeed, Walk walk, Today today, Money cashLeft) {
    boolean gossip =
        walk.toStall()
            && !today.gossiped()
            && SeededRandom.forPurpose(daySeed, purpose("gossip", walk))
                .chance(odds.gossipChance());
    Money stolen = Money.ZERO;
    if (walk.takesStairs()
        && !today.pickpocketed()
        && cashLeft.isGreaterThan(Money.ZERO)
        && SeededRandom.forPurpose(daySeed, purpose("pickpocket", walk))
            .chance(odds.pickpocketChance())) {
      stolen =
          cashLeft.isLessThan(Money.of(odds.pickpocketAmount()))
              ? cashLeft
              : Money.of(odds.pickpocketAmount());
    }
    return new Outcome(gossip ? odds.gossipMinutes() : 0, gossip, stolen);
  }

  private static String purpose(String event, Walk walk) {
    return "market:" + event + ":" + walk.departure().minutes() + ":" + walk.destination();
  }

  /**
   * @param destination a stall id, or the market entrance on the way home
   * @param toStall false on the way home: the neighbour only stops players still shopping
   * @param takesStairs the route changes floor
   */
  public record Walk(
      String destination, GameClock departure, boolean toStall, boolean takesStairs) {}

  public record Today(boolean gossiped, boolean pickpocketed) {}

  /**
   * @param extraMinutes minutes lost to the gossip, added to the walk
   * @param stolen money taken by the pickpocket, zero when nothing happened
   */
  public record Outcome(int extraMinutes, boolean gossip, Money stolen) {

    public boolean pickpocket() {
      return stolen.isGreaterThan(Money.ZERO);
    }
  }
}
