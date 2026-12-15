package com.hagglemaster.game.shop;

import com.hagglemaster.game.player.PlayerProfile;
import com.hagglemaster.game.shared.PlayerId;
import java.util.List;
import java.util.Set;

/** Public API of the shop module: the piggy-bank shop. */
public interface Shop {

  List<Offer> items(Set<String> ownedSkills);

  /** Pays from the piggy bank and returns the player afterwards. */
  PlayerProfile buy(PlayerId playerId, String itemId);

  /**
   * @param owned true only for a skill the player has; snacks are never owned
   */
  record Offer(String itemId, String kind, long price, boolean owned) {}
}
