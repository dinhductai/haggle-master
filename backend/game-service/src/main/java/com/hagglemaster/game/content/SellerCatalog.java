package com.hagglemaster.game.content;

import java.util.List;
import java.util.Map;

/** Pricing globals, personality parameters and sellers ({@code content/sellers.yaml}). */
public record SellerCatalog(
    Globals globals, Map<Personality, PersonalityParams> personalities, List<Seller> sellers) {

  public SellerCatalog {
    personalities = ContentCollections.copy(personalities);
    sellers = ContentCollections.copy(sellers);
  }

  /**
   * Game-wide tuning values.
   *
   * @param costFactor seller cost as a share of the market price
   * @param moodRange daily seller mood is drawn from plus or minus this share
   * @param dignityPerSession dignity a player starts each court session with
   * @param reputationMarkup ask multiplier at other stalls after a ban for the same item
   * @param sweetTalkBonus threshold drop multiplier with the SWEET_TALK skill
   * @param randomEvents odds and costs of the market's random events
   */
  public record Globals(
      double costFactor,
      double moodRange,
      int dignityPerSession,
      double reputationMarkup,
      BannedPolicy bannedPolicy,
      double sweetTalkBonus,
      RandomEventOdds randomEvents) {}

  /**
   * Random events on the way through the market (docs/03-domain-rules.md section 5). Each happens
   * at most once a day.
   *
   * @param gossipChance chance, per walk to a stall, that the neighbour stops the player
   * @param gossipMinutes minutes the gossip costs
   * @param pickpocketChance chance, per walk that takes the stairs, of being pickpocketed
   * @param pickpocketAmount VND taken, or all the cash left when there is less
   */
  public record RandomEventOdds(
      double gossipChance, int gossipMinutes, double pickpocketChance, long pickpocketAmount) {}

  /** What happens when the player runs out of dignity (open question 1). */
  public enum BannedPolicy {
    SWITCH_STALL,
    GO_HOME
  }

  /** Haggling parameters of one personality (docs/03-domain-rules.md section 4). */
  public record PersonalityParams(
      double askMarkup,
      double thresholdFactor,
      double complaintDropFactor,
      double concession,
      double acceptMargin,
      int patience) {}

  /**
   * A seller; display name lives under {@code sellers.<id>.name}.
   *
   * @param flagChances daily probability of each stall flag
   */
  public record Seller(String id, Personality personality, Map<StallFlag, Double> flagChances) {

    public Seller {
      flagChances = ContentCollections.copy(flagChances);
    }
  }
}
