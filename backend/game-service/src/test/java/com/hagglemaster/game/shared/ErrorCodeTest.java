package com.hagglemaster.game.shared;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class ErrorCodeTest {

  /** Copy of docs/04-api.md section 7; change both together. */
  private static final Map<String, Integer> DOCUMENTED = new LinkedHashMap<>();

  static {
    DOCUMENTED.put("VALIDATION_ERROR", 400);
    DOCUMENTED.put("UNAUTHENTICATED", 401);
    DOCUMENTED.put("FORBIDDEN", 403);
    DOCUMENTED.put("INSUFFICIENT_CASH", 402);
    DOCUMENTED.put("INSUFFICIENT_PIGGY", 402);
    DOCUMENTED.put("DAY_NOT_FOUND", 404);
    DOCUMENTED.put("SESSION_NOT_FOUND", 404);
    DOCUMENTED.put("STALL_NOT_FOUND", 404);
    DOCUMENTED.put("SESSION_NOT_OPEN", 409);
    DOCUMENTED.put("STALL_BANNED", 409);
    DOCUMENTED.put("ITEM_ALREADY_BOUGHT", 409);
    DOCUMENTED.put("ITEM_NOT_ON_LIST", 409);
    DOCUMENTED.put("COMPLAINT_NOT_AVAILABLE", 409);
    DOCUMENTED.put("COMPLAINT_ALREADY_USED", 409);
    DOCUMENTED.put("DEADLINE_PASSED", 409);
    DOCUMENTED.put("SKILL_ALREADY_OWNED", 409);
    DOCUMENTED.put("CONCURRENT_MODIFICATION", 409);
    DOCUMENTED.put("GUEST_ALREADY_MERGED", 409);
    DOCUMENTED.put("RATE_LIMITED", 429);
    DOCUMENTED.put("UNSUPPORTED_REQUEST", 404);
    DOCUMENTED.put("INTERNAL_ERROR", 500);
  }

  @Test
  void codesAndStatusesMatchTheApiDocument() {
    Map<String, Integer> actual =
        Arrays.stream(ErrorCode.values())
            .collect(
                Collectors.toMap(
                    Enum::name, ErrorCode::httpStatus, (a, b) -> a, LinkedHashMap::new));

    assertThat(actual).containsExactlyEntriesOf(DOCUMENTED);
  }
}
