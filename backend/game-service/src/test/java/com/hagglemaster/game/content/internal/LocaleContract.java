package com.hagglemaster.game.content.internal;

import com.hagglemaster.game.content.Complaint;
import com.hagglemaster.game.content.GameContent;
import com.hagglemaster.game.content.Item;
import com.hagglemaster.game.content.MarketLayout;
import com.hagglemaster.game.content.SellerCatalog;
import com.hagglemaster.game.content.ShopItem;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Checks that the locale files cover every id and dialogue key the server can return (the API only
 * sends ids and LineRefs, so a missing translation is a broken screen). Test-only: the backend
 * never reads the locale files at runtime.
 */
final class LocaleContract {

  /** Expected shape of one locale entry: plain text, or an array with exactly this many lines. */
  record Expectation(Integer lineCount) {
    static final Expectation TEXT = new Expectation(null);
  }

  private static final Pattern PARAM = Pattern.compile("\\{(\\w+)}");

  private LocaleContract() {}

  static Map<String, Expectation> expectedKeys(GameContent content) {
    Map<String, Expectation> keys = new LinkedHashMap<>();
    for (Item item : content.items()) {
      for (String part : List.of("name", "quantity", "unit")) {
        keys.put("items." + item.id() + "." + part, Expectation.TEXT);
      }
    }
    for (SellerCatalog.Seller seller : content.sellerCatalog().sellers()) {
      keys.put("sellers." + seller.id() + ".name", Expectation.TEXT);
    }
    for (MarketLayout.Floor floor : content.layout().floors()) {
      keys.put("floors." + floor.id() + ".name", Expectation.TEXT);
    }
    for (MarketLayout.Stall stall : content.layout().stalls()) {
      keys.put("stalls." + stall.id() + ".sign", Expectation.TEXT);
    }
    for (Complaint complaint : content.complaints()) {
      keys.put("complaints." + complaint.id(), Expectation.TEXT);
    }
    List<String> outcomes = new ArrayList<>(content.outcomes().punished());
    outcomes.addAll(content.outcomes().late());
    outcomes.addAll(content.outcomes().praised());
    outcomes.forEach(id -> keys.put("outcomes." + id, Expectation.TEXT));
    for (ShopItem shopItem : content.shopItems()) {
      keys.put("shop." + shopItem.id() + ".name", Expectation.TEXT);
      keys.put("shop." + shopItem.id() + ".description", Expectation.TEXT);
    }
    keys.put("dialogue.beepWord", Expectation.TEXT);
    content
        .dialogue()
        .lineCounts()
        .forEach((key, count) -> keys.put("dialogue." + key, new Expectation(count)));
    return keys;
  }

  /** Returns every problem as {@code locale: key: problem}; empty when both files are complete. */
  static List<String> check(GameContent content, Map<String, Object> vi, Map<String, Object> en) {
    Map<String, Expectation> expected = expectedKeys(content);
    List<String> problems = new ArrayList<>();
    checkLocale("vi", vi, expected, problems);
    checkLocale("en", en, expected, problems);
    for (String key : expected.keySet()) {
      if (vi.containsKey(key) && en.containsKey(key)) {
        Set<String> viParams = params(vi.get(key));
        Set<String> enParams = params(en.get(key));
        if (!viParams.equals(enParams)) {
          problems.add(key + ": placeholders differ, vi " + viParams + " vs en " + enParams);
        }
      }
    }
    return problems;
  }

  private static void checkLocale(
      String locale,
      Map<String, Object> entries,
      Map<String, Expectation> expected,
      List<String> problems) {
    expected.forEach(
        (key, expectation) -> {
          Object value = entries.get(key);
          if (value == null) {
            problems.add(locale + ": " + key + ": missing");
          } else if (expectation.lineCount() == null && !(value instanceof String)) {
            problems.add(locale + ": " + key + ": expected text");
          } else if (expectation.lineCount() != null) {
            checkLines(locale, key, value, expectation.lineCount(), problems);
          } else if (((String) value).isBlank()) {
            problems.add(locale + ": " + key + ": empty text");
          }
        });
    entries.keySet().stream()
        .filter(key -> !expected.containsKey(key))
        .forEach(key -> problems.add(locale + ": " + key + ": not used by any content"));
  }

  private static void checkLines(
      String locale, String key, Object value, int expectedCount, List<String> problems) {
    if (!(value instanceof List<?> lines)) {
      problems.add(locale + ": " + key + ": expected an array of " + expectedCount + " lines");
    } else if (lines.size() != expectedCount) {
      problems.add(
          locale
              + ": "
              + key
              + ": has "
              + lines.size()
              + " lines, dialogue.yaml says "
              + expectedCount);
    } else if (lines.stream().anyMatch(l -> !(l instanceof String s) || s.isBlank())) {
      problems.add(locale + ": " + key + ": contains an empty line");
    }
  }

  private static Set<String> params(Object value) {
    Set<String> params = new TreeSet<>();
    List<?> texts = value instanceof List<?> list ? list : List.of(value);
    for (Object text : texts) {
      Matcher matcher = PARAM.matcher(String.valueOf(text));
      while (matcher.find()) {
        params.add(matcher.group(1));
      }
    }
    return params;
  }
}
