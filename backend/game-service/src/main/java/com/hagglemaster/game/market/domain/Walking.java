package com.hagglemaster.game.market.domain;

import com.hagglemaster.game.content.MarketLayout;
import com.hagglemaster.game.content.MarketLayout.FloorPoint;
import com.hagglemaster.game.content.MarketLayout.Stairs;
import com.hagglemaster.game.content.MarketLayout.Stall;

/**
 * Walking distances on the market layout (docs/03-domain-rules.md section 5). Same floor: the
 * horizontal gap. Other floor: walk to the stairs, climb {@code lengthPx}, walk from the stairs;
 * with several stairs the shortest route wins.
 */
public final class Walking {

  private final MarketLayout layout;

  public Walking(MarketLayout layout) {
    this.layout = layout;
  }

  public FloorPoint entrance() {
    return layout.entrance();
  }

  /** Where the player stands to talk to the stall's seller. */
  public static FloorPoint standingPoint(Stall stall) {
    return new FloorPoint(stall.floor(), stall.standX());
  }

  public int distancePx(FloorPoint from, FloorPoint to) {
    if (from.floor().equals(to.floor())) {
      return Math.abs(from.x() - to.x());
    }
    int best = Integer.MAX_VALUE;
    for (Stairs stairs : layout.stairs()) {
      int route = viaStairs(from, to, stairs);
      best = Math.min(best, route);
    }
    if (best == Integer.MAX_VALUE) {
      throw new IllegalStateException("No stairs between " + from.floor() + " and " + to.floor());
    }
    return best;
  }

  /** Whether the route takes the stairs. */
  public static boolean changesFloor(FloorPoint from, FloorPoint to) {
    return !from.floor().equals(to.floor());
  }

  /** {@code ceil(distance / walkSpeed)}; standing still costs nothing. */
  public int minutes(FloorPoint from, FloorPoint to) {
    int px = distancePx(from, to);
    int speed = layout.walkSpeedPxPerMinute();
    return (px + speed - 1) / speed;
  }

  private static int viaStairs(FloorPoint from, FloorPoint to, Stairs stairs) {
    FloorPoint fromEnd;
    FloorPoint toEnd;
    if (stairs.bottom().floor().equals(from.floor()) && stairs.top().floor().equals(to.floor())) {
      fromEnd = stairs.bottom();
      toEnd = stairs.top();
    } else if (stairs.top().floor().equals(from.floor())
        && stairs.bottom().floor().equals(to.floor())) {
      fromEnd = stairs.top();
      toEnd = stairs.bottom();
    } else {
      return Integer.MAX_VALUE;
    }
    return Math.abs(from.x() - fromEnd.x()) + stairs.lengthPx() + Math.abs(toEnd.x() - to.x());
  }
}
