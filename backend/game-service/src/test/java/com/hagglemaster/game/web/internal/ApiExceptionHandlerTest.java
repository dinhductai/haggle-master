package com.hagglemaster.game.web.internal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hagglemaster.game.shared.ErrorCode;
import com.hagglemaster.game.shared.GameException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(ApiExceptionHandlerTest.ProbeController.class)
@Import(ApiExceptionHandlerTest.ProbeController.class)
class ApiExceptionHandlerTest {

  @Autowired private MockMvc mockMvc;

  @Test
  void gameExceptionBecomesProblemWithCodeAndItsStatus() throws Exception {
    expectProblem(mockMvc.perform(get("/probe/game/STALL_BANNED")), 409, "STALL_BANNED")
        .andExpect(jsonPath("$.detail").value("refused: STALL_BANNED"));
    expectProblem(mockMvc.perform(get("/probe/game/DAY_NOT_FOUND")), 404, "DAY_NOT_FOUND");
    expectProblem(mockMvc.perform(get("/probe/game/INSUFFICIENT_CASH")), 402, "INSUFFICIENT_CASH");
  }

  @Test
  void invalidBodyIsValidationError() throws Exception {
    expectProblem(
        mockMvc.perform(
            post("/probe/offers")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":-1}")),
        400,
        "VALIDATION_ERROR");
  }

  @Test
  void malformedJsonAndWrongPathTypeAreValidationErrors() throws Exception {
    expectProblem(
        mockMvc.perform(post("/probe/offers").contentType(MediaType.APPLICATION_JSON).content("{")),
        400,
        "VALIDATION_ERROR");
    expectProblem(mockMvc.perform(get("/probe/number/abc")), 400, "VALIDATION_ERROR");
  }

  @Test
  void unknownPathAndWrongMethodAreUnsupportedRequests() throws Exception {
    expectProblem(mockMvc.perform(get("/probe/nothing-here")), 404, "UNSUPPORTED_REQUEST");
    expectProblem(mockMvc.perform(delete("/probe/offers")), 405, "UNSUPPORTED_REQUEST");
  }

  @Test
  void optimisticLockIsConcurrentModification() throws Exception {
    expectProblem(mockMvc.perform(get("/probe/lock")), 409, "CONCURRENT_MODIFICATION");
  }

  @Test
  void unexpectedErrorHidesItsMessage() throws Exception {
    expectProblem(mockMvc.perform(get("/probe/boom")), 500, "INTERNAL_ERROR")
        .andExpect(jsonPath("$.detail").value("Unexpected server error."));
  }

  private static ResultActions expectProblem(ResultActions result, int status, String code)
      throws Exception {
    return result
        .andExpect(status().is(status))
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(status))
        .andExpect(jsonPath("$.code").value(code));
  }

  /** Nested in a test class, so component scanning of other tests never picks it up. */
  @RestController
  static class ProbeController {

    record OfferRequest(@Positive long amount) {}

    @GetMapping("/probe/game/{code}")
    String game(@PathVariable ErrorCode code) {
      throw new GameException(code, "refused: " + code);
    }

    @PostMapping("/probe/offers")
    String offer(@Valid @RequestBody OfferRequest request) {
      return "ok";
    }

    @GetMapping("/probe/number/{value}")
    String number(@PathVariable int value) {
      return "ok";
    }

    @GetMapping("/probe/lock")
    String lock() {
      throw new ObjectOptimisticLockingFailureException("Day", "42");
    }

    @GetMapping("/probe/boom")
    String boom() {
      throw new IllegalStateException("secret internal detail");
    }
  }
}
