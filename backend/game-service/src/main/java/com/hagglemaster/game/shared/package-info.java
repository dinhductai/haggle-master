/**
 * Shared kernel: small value types every module uses (money, game clock, player id, seeded
 * randomness). Declared open so modules depend on it without going through a facade; it must stay
 * free of business rules and of dependencies on other modules.
 */
@ApplicationModule(type = ApplicationModule.Type.OPEN)
package com.hagglemaster.game.shared;

import org.springframework.modulith.ApplicationModule;
