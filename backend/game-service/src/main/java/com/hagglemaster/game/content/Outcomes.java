package com.hagglemaster.game.content;

import java.util.List;

/**
 * Ids of the endings after going home ({@code content/outcomes.yaml}). A late arrival always draws
 * from {@code late}. Titles live under {@code outcomes.<id>}.
 */
public record Outcomes(List<String> punished, List<String> late, List<String> praised) {

  public Outcomes {
    punished = ContentCollections.copy(punished);
    late = ContentCollections.copy(late);
    praised = ContentCollections.copy(praised);
  }
}
