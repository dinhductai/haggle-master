package com.hagglemaster.game.player.internal;

import com.hagglemaster.game.player.PlayerProfile;
import com.hagglemaster.game.player.Players;
import com.hagglemaster.game.web.CurrentPlayer;
import com.hagglemaster.game.web.CurrentPlayerLookup;
import com.hagglemaster.game.web.PlayerSubject;
import java.util.Set;
import org.springframework.stereotype.Component;

/** Lets every controller receive the {@link CurrentPlayer} without depending on this module. */
@Component
class PlayerLookup implements CurrentPlayerLookup {

  private final Players players;

  PlayerLookup(Players players) {
    this.players = players;
  }

  @Override
  public CurrentPlayer lookup(PlayerSubject subject) {
    PlayerProfile profile = players.profile(players.register(subject));
    return new CurrentPlayer(profile.id(), Set.copyOf(profile.skills()));
  }
}
