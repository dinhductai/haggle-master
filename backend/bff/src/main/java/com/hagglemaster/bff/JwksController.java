package com.hagglemaster.bff;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code GET /internal/jwks.json}: the public key game-service checks guest tokens with. Public
 * keys are no secret, but in production only the Docker network reaches it: Caddy forwards {@code
 * /api}, {@code /oauth2}, {@code /login} and {@code /logout} only.
 */
@RestController
class JwksController {

  private final GuestTokens tokens;

  JwksController(GuestTokens tokens) {
    this.tokens = tokens;
  }

  @GetMapping(value = "/internal/jwks.json", produces = "application/jwk-set+json")
  Map<String, Object> jwks() {
    return tokens.publicKeys();
  }
}
