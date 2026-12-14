package com.hagglemaster.game;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

/** Fails the build when a module reaches into another module's internals or forms a cycle. */
class ModularityTest {

  private final ApplicationModules modules = ApplicationModules.of(GameServiceApplication.class);

  @Test
  void verifiesModuleBoundaries() {
    modules.verify();
  }
}
