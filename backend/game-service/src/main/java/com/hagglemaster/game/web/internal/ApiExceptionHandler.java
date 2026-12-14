package com.hagglemaster.game.web.internal;

import com.hagglemaster.game.shared.ErrorCode;
import com.hagglemaster.game.shared.GameException;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Every error leaves the API as {@code application/problem+json} with a {@code code} property
 * (docs/04-api.md section 7). Players read text mapped from the code on the client; {@code detail}
 * is for developers and never carries internal exception messages.
 */
@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

  static final String CODE = "code";

  private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

  @ExceptionHandler(GameException.class)
  ResponseEntity<ProblemDetail> handleGame(GameException e) {
    return problem(e.code(), HttpStatus.valueOf(e.code().httpStatus()), e.getMessage());
  }

  @ExceptionHandler(ConstraintViolationException.class)
  ResponseEntity<ProblemDetail> handleConstraintViolation(ConstraintViolationException e) {
    return problem(ErrorCode.VALIDATION_ERROR, HttpStatus.BAD_REQUEST, e.getMessage());
  }

  @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
  ResponseEntity<ProblemDetail> handleOptimisticLock(ObjectOptimisticLockingFailureException e) {
    return problem(
        ErrorCode.CONCURRENT_MODIFICATION,
        HttpStatus.CONFLICT,
        "The state changed in another request; reload it.");
  }

  @ExceptionHandler(Exception.class)
  ResponseEntity<ProblemDetail> handleUnexpected(Exception e) {
    log.error("Unhandled error", e);
    return problem(
        ErrorCode.INTERNAL_ERROR, HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected server error.");
  }

  /**
   * Adds {@code code} to the problem details Spring builds for its own MVC exceptions. Overrides
   * the last step, because the body is often created after {@code handleExceptionInternal}.
   */
  @Override
  protected ResponseEntity<Object> createResponseEntity(
      Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
    if (body instanceof ProblemDetail problem) {
      problem.setProperty(CODE, codeForFrameworkStatus(status));
    }
    return super.createResponseEntity(body, headers, status, request);
  }

  private static ErrorCode codeForFrameworkStatus(HttpStatusCode status) {
    if (status.value() == HttpStatus.BAD_REQUEST.value()) {
      return ErrorCode.VALIDATION_ERROR;
    }
    return status.is5xxServerError() ? ErrorCode.INTERNAL_ERROR : ErrorCode.UNSUPPORTED_REQUEST;
  }

  private static ResponseEntity<ProblemDetail> problem(
      ErrorCode code, HttpStatus status, String detail) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setProperty(CODE, code);
    return ResponseEntity.status(status).body(problem);
  }
}
