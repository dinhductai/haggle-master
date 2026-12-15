package com.hagglemaster.game.shared;

import java.util.Map;
import java.util.Objects;

/**
 * A dialogue line chosen by the server: a key into the locale files plus numbers or ids to fill in
 * (docs/04-api.md). Never display text.
 */
public record LineRef(String key, Map<String, Object> params) {

  public LineRef {
    Objects.requireNonNull(key, "key");
    params = Map.copyOf(params);
  }

  /** {@code <base>.<index>}, picked by seed from {@code count} lines. */
  public static LineRef pick(
      String base, int count, SeededRandom random, Map<String, Object> params) {
    return new LineRef(base + "." + random.nextInt(count), params);
  }
}
