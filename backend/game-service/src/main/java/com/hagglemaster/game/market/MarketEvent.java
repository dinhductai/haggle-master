package com.hagglemaster.game.market;

/** Something that happened to the player on a walk (docs/03-domain-rules.md section 5). */
public enum MarketEvent {
  /** The neighbour stopped the player for a chat; the walk took longer. */
  GOSSIP,
  /** A pickpocket on the stairs took some cash. */
  PICKPOCKET
}
