package com.hagglemaster.game.courtroom.domain;

import com.hagglemaster.game.shared.LineRef;

/**
 * How the courtroom reacts to an action: the seller's line, the judge's line (null when the judge
 * stays quiet), and whether the cats laugh as the player loses a heart.
 */
public record Reaction(
    LineRef sellerLine, LineRef judgeLine, boolean catsLaugh, boolean heartLost) {}
