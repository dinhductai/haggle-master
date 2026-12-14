package com.hagglemaster.game.content.internal;

import com.hagglemaster.game.content.Complaint;
import com.hagglemaster.game.content.Dialogue;
import com.hagglemaster.game.content.GameContent;
import com.hagglemaster.game.content.Item;
import com.hagglemaster.game.content.MarketLayout;
import com.hagglemaster.game.content.Outcomes;
import com.hagglemaster.game.content.SellerCatalog;
import com.hagglemaster.game.content.ShopItem;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.dataformat.yaml.YAMLMapper;

/**
 * Parses the content directory into {@link GameContent}. Parsing is strict: an unknown key (for
 * example a misspelled condition) or an unknown enum value fails with the file name in the message.
 * Semantic checks are done by {@link ContentValidator}.
 */
public final class ContentLoader {

  static final String ITEMS = "items.yaml";
  static final String SELLERS = "sellers.yaml";
  static final String COMPLAINTS = "complaints.yaml";
  static final String DIALOGUE = "dialogue.yaml";
  static final String OUTCOMES = "outcomes.yaml";
  static final String SHOP = "shop.yaml";
  static final String LAYOUT = "market-layout.json";

  private final ObjectMapper yaml =
      YAMLMapper.builder()
          .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
          .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
          .build();
  private final ObjectMapper json =
      JsonMapper.builder()
          .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
          .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
          .build();

  public GameContent load(Path directory) {
    if (!Files.isDirectory(directory)) {
      throw new InvalidContentException(
          List.of("content directory not found: " + directory.toAbsolutePath()));
    }
    return new GameContent(
        read(yaml, directory, ITEMS, ItemsFile.class).items(),
        read(yaml, directory, SELLERS, SellerCatalog.class),
        read(yaml, directory, COMPLAINTS, ComplaintsFile.class).complaints(),
        toDialogue(read(yaml, directory, DIALOGUE, DialogueFile.class)),
        read(yaml, directory, OUTCOMES, Outcomes.class),
        read(yaml, directory, SHOP, ShopFile.class).items(),
        read(json, directory, LAYOUT, MarketLayout.class));
  }

  private static <T> T read(ObjectMapper mapper, Path directory, String file, Class<T> type) {
    Path path = directory.resolve(file);
    try (InputStream in = Files.newInputStream(path)) {
      T value = mapper.readValue(in, type);
      if (value == null) {
        throw new InvalidContentException(List.of(file + ": file is empty"));
      }
      return value;
    } catch (IOException e) {
      throw new InvalidContentException(List.of(file + ": cannot read (" + e.getMessage() + ")"));
    } catch (JacksonException e) {
      throw new InvalidContentException(List.of(file + ": " + e.getOriginalMessage()));
    }
  }

  /** Flattens {@code seller.callout: {BRASH: 2}} into {@code seller.callout.BRASH -> 2}. */
  private static Dialogue toDialogue(DialogueFile file) {
    Map<String, Integer> counts = new LinkedHashMap<>();
    if (file.lines() == null) {
      throw new InvalidContentException(List.of(DIALOGUE + ": missing 'lines'"));
    }
    file.lines().forEach((key, value) -> flatten(key, value, counts));
    return new Dialogue(counts);
  }

  private static void flatten(String key, Object value, Map<String, Integer> counts) {
    if (value instanceof Integer count) {
      counts.put(key, count);
    } else if (value instanceof Map<?, ?> nested) {
      nested.forEach((child, childValue) -> flatten(key + "." + child, childValue, counts));
    } else {
      throw new InvalidContentException(
          List.of(DIALOGUE + ": " + key + ": expected a line count or a map, got " + value));
    }
  }

  private record ItemsFile(List<Item> items) {}

  private record ComplaintsFile(List<Complaint> complaints) {}

  private record DialogueFile(Map<String, Object> lines) {}

  private record ShopFile(List<ShopItem> items) {}
}
