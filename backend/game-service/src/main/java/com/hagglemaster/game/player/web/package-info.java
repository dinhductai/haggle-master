/**
 * Player HTTP layer. Exposed as the named interface {@code web} so the shop answers a purchase with
 * the same {@link com.hagglemaster.game.player.web.PlayerView} as {@code GET /api/me}.
 */
@NamedInterface("web")
package com.hagglemaster.game.player.web;

import org.springframework.modulith.NamedInterface;
