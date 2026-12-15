package com.hagglemaster.game;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import tools.jackson.databind.JsonNode;

/** Walks a whole JSON response and fails on any field that would leak a secret price. */
public final class SecretScan {

  /** Server-only prices (docs/03-domain-rules.md): never in a response, at any depth. */
  public static final Set<String> SECRET_FIELDS = Set.of("threshold", "cost", "seed");

  private SecretScan() {}

  public static void assertNoSecrets(JsonNode json) {
    List<String> found = new ArrayList<>();
    collect(json, "$", found);
    assertThat(found).as("secret fields in response").isEmpty();
  }

  private static void collect(JsonNode node, String path, List<String> found) {
    if (node.isObject()) {
      for (var entry : node.properties()) {
        String child = path + "." + entry.getKey();
        if (SECRET_FIELDS.contains(entry.getKey())) {
          found.add(child);
        }
        collect(entry.getValue(), child, found);
      }
    } else if (node.isArray()) {
      for (int i = 0; i < node.size(); i++) {
        collect(node.get(i), path + "[" + i + "]", found);
      }
    }
  }
}
