package com.hagglemaster.game.content.internal;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Where the game content lives. The content is kept outside the repository, so the directory is
 * always configured ({@code GAME_CONTENT_DIR}); tests point it at the synthetic fixture.
 */
@ConfigurationProperties("game.content")
public record ContentProperties(Path dir) {}
