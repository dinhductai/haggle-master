package com.hagglemaster.game.health;

import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.health.contributor.Status;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public health check for the game API.
 *
 * <p>Actuator listens on a separate management port that is never published, so this endpoint
 * exposes only the aggregate status, without component details.
 */
@RestController
@RequestMapping("/api/health")
class HealthController {

  private final HealthEndpoint healthEndpoint;

  HealthController(HealthEndpoint healthEndpoint) {
    this.healthEndpoint = healthEndpoint;
  }

  @GetMapping
  ResponseEntity<HealthResponse> health() {
    Status status = healthEndpoint.health().getStatus();
    HttpStatus httpStatus =
        Status.UP.equals(status) ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE;
    return ResponseEntity.status(httpStatus).body(new HealthResponse(status.getCode()));
  }

  record HealthResponse(String status) {}
}
