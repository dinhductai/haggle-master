package com.hagglemaster.game.content.internal;

import java.util.List;

/** Content cannot be used; the application must not start. Lists every problem found. */
public class InvalidContentException extends RuntimeException {

  private final List<String> problems;

  public InvalidContentException(List<String> problems) {
    super("Invalid game content:\n  - " + String.join("\n  - ", problems));
    this.problems = List.copyOf(problems);
  }

  public List<String> problems() {
    return problems;
  }
}
