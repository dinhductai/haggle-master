package com.hagglemaster.game.web;

import com.hagglemaster.game.shared.PlayerId;
import java.util.Objects;
import java.util.Set;

/**
 * The calling player, resolved before the controller runs. Declare it as a controller parameter;
 * modules get the player's id and skills without depending on the player module.
 */
public record CurrentPlayer(PlayerId id, Set<String> skills) {

  public CurrentPlayer {
    Objects.requireNonNull(id, "id");
    skills = Set.copyOf(skills);
  }

  public boolean hasSkill(String skillId) {
    return skills.contains(skillId);
  }
}
