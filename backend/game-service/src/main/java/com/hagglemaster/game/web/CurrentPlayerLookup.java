package com.hagglemaster.game.web;

/**
 * Turns a trusted subject into the {@link CurrentPlayer}, creating the player on first sight.
 * Implemented by the player module; the web module only calls it, so modules that need the caller
 * do not depend on the player module.
 */
public interface CurrentPlayerLookup {

  CurrentPlayer lookup(PlayerSubject subject);
}
