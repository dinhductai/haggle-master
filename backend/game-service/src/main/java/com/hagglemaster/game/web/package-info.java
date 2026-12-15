/**
 * Web foundation shared by every controller: the error format (problem+json with a {@code code})
 * and the identity of the caller ({@link com.hagglemaster.game.web.PlayerSubject}, {@link
 * com.hagglemaster.game.web.CurrentPlayer}). Depends on no other game module: the player module
 * implements {@link com.hagglemaster.game.web.CurrentPlayerLookup}.
 */
package com.hagglemaster.game.web;
