package com.hagglemaster.game.content;

import java.util.Map;

/**
 * How many lines each dialogue key has ({@code content/dialogue.yaml}). The server picks an index
 * by seed and returns a {@code LineRef}; the text lives under {@code dialogue.<key>}.
 *
 * @param lineCounts flattened key (e.g. {@code seller.callout.BRASH}) to number of lines
 */
public record Dialogue(Map<String, Integer> lineCounts) {

  public Dialogue {
    lineCounts = ContentCollections.copy(lineCounts);
  }

  /** Seller keys are split by personality: {@code seller.<situation>.<PERSONALITY>}. */
  public static String sellerKey(String situation, Personality personality) {
    return "seller." + situation + "." + personality.name();
  }
}
