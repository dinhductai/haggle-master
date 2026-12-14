package com.hagglemaster.game.content;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

/**
 * Floors, stairs, entrance and stalls in logical pixels ({@code content/market-layout.json}),
 * shared by the client (drawing, walking) and the server (travel time).
 *
 * @param walkSpeedPxPerMinute logical pixels walked per in-game minute
 * @param homeWalkMinutes minutes from the market entrance to home
 */
@JsonIgnoreProperties({"_comment", "distanceRule"})
public record MarketLayout(
    Size size,
    int walkSpeedPxPerMinute,
    int homeWalkMinutes,
    List<Floor> floors,
    List<Stairs> stairs,
    FloorPoint entrance,
    List<Stall> stalls) {

  public MarketLayout {
    floors = ContentCollections.copy(floors);
    stairs = ContentCollections.copy(stairs);
    stalls = ContentCollections.copy(stalls);
  }

  public record Size(int width, int height) {}

  /** A walkable floor between {@code xMin} and {@code xMax}; display name under floors.<id>. */
  public record Floor(String id, int feetY, int xMin, int xMax) {}

  /** A position on a floor. */
  public record FloorPoint(String floor, int x) {}

  /** Connects two floors; walking it costs {@code lengthPx}. */
  public record Stairs(String id, FloorPoint bottom, FloorPoint top, int lengthPx) {}

  /**
   * A stall with a fixed seller and goods; the sign text lives under {@code stalls.<id>.sign}.
   *
   * @param standX where the player stands to talk to the seller
   */
  public record Stall(
      String id,
      String sellerId,
      String floor,
      int xMin,
      int xMax,
      int standX,
      StallLocation location,
      List<String> items) {

    public Stall {
      items = ContentCollections.copy(items);
    }
  }
}
