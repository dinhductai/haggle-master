package com.hagglemaster.game.courtroom.domain;

import com.hagglemaster.game.shared.Money;

/**
 * Facts a session needs to judge one action, gathered by the caller from the day, the content and
 * the player. Not stored with the session: all of it can be read again.
 *
 * @param complaintDropFactor the seller personality's factor, already multiplied by the SWEET_TALK
 *     bonus when the player owns that skill
 * @param cashLeft money still in the player's pocket
 */
public record Terms(
    Money marketPrice,
    Money cost,
    double concession,
    double acceptMargin,
    int patience,
    double complaintDropFactor,
    Money cashLeft) {}
