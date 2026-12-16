package com.hagglemaster.game.web.internal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * game-service without profile dev-noauth: the only identity is a JWT from Keycloak or the BFF
 * (docs/02-architecture.md section 4). Both issuers publish their keys from a small JDK HTTP
 * server, and the test signs its own tokens.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class JwtAuthIT {

  private static final String KEYCLOAK_ISSUER = "http://keycloak.test/realms/hagglemaster";
  private static final String BFF_ISSUER = "http://bff.test";
  private static final String CLIENT_ID = "bff";

  private static final RSAKey KEYCLOAK_KEY = rsaKey("keycloak-key");
  private static final RSAKey BFF_KEY = rsaKey("bff-key");
  private static final RSAKey STRANGER_KEY = rsaKey("bff-key");

  private static final HttpServer JWKS = jwksServer();

  @Container @ServiceConnection
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7");

  @Autowired private MockMvc mockMvc;

  @DynamicPropertySource
  static void issuers(DynamicPropertyRegistry registry) {
    String base = "http://127.0.0.1:" + JWKS.getAddress().getPort();
    registry.add("game.security.keycloak.issuer", () -> KEYCLOAK_ISSUER);
    registry.add("game.security.keycloak.jwk-set-uri", () -> base + "/keycloak");
    registry.add("game.security.keycloak.client-id", () -> CLIENT_ID);
    registry.add("game.security.bff.issuer", () -> BFF_ISSUER);
    registry.add("game.security.bff.jwk-set-uri", () -> base + "/bff");
  }

  @AfterAll
  static void stopJwks() {
    JWKS.stop(0);
  }

  @Test
  void guestTokenSignedByTheBffIsAGuest() throws Exception {
    me(token(BFF_KEY, BFF_ISSUER, guest(), c -> {}))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.kind").value("GUEST"))
        .andExpect(jsonPath("$.displayName").isEmpty())
        .andExpect(jsonPath("$.guestTag").isNumber());
  }

  @Test
  void keycloakTokenIsAUserWithTheirChosenName() throws Exception {
    String sub = UUID.randomUUID().toString();

    me(token(KEYCLOAK_KEY, KEYCLOAK_ISSUER, sub, keycloak("tai")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.kind").value("USER"))
        .andExpect(jsonPath("$.displayName").value("tai"))
        .andExpect(jsonPath("$.guestTag").isEmpty());
  }

  @Test
  void renameInKeycloakShowsOnTheNextRequest() throws Exception {
    String sub = UUID.randomUUID().toString();
    me(token(KEYCLOAK_KEY, KEYCLOAK_ISSUER, sub, keycloak("old-name"))).andExpect(status().isOk());

    me(token(KEYCLOAK_KEY, KEYCLOAK_ISSUER, sub, keycloak("new-name")))
        .andExpect(jsonPath("$.displayName").value("new-name"));
  }

  @Test
  void noTokenIsUnauthenticated() throws Exception {
    expectUnauthenticated(mockMvc.perform(get("/api/me")));
  }

  @Test
  void devHeaderIsIgnoredOutsideDevNoAuth() throws Exception {
    expectUnauthenticated(mockMvc.perform(get("/api/me").header("X-Dev-Subject", guest())));
  }

  @Test
  void healthNeedsNoToken() throws Exception {
    mockMvc.perform(get("/api/health")).andExpect(status().isOk());
  }

  @Test
  void tokenSignedWithAnUnknownKeyIsRefused() throws Exception {
    expectUnauthenticated(me(token(STRANGER_KEY, BFF_ISSUER, guest(), c -> {})));
  }

  @Test
  void expiredTokenIsRefused() throws Exception {
    Instant past = Instant.now().minusSeconds(3600);
    expectUnauthenticated(
        me(
            token(
                BFF_KEY,
                BFF_ISSUER,
                guest(),
                c ->
                    c.issueTime(Date.from(past))
                        .expirationTime(Date.from(past.plusSeconds(300))))));
  }

  @Test
  void unknownIssuerIsRefused() throws Exception {
    expectUnauthenticated(me(token(BFF_KEY, "http://evil.test", guest(), c -> {})));
  }

  @Test
  void keycloakUserCannotPoseAsAGuest() throws Exception {
    expectUnauthenticated(me(token(KEYCLOAK_KEY, KEYCLOAK_ISSUER, guest(), keycloak("tai"))));
  }

  @Test
  void bffCannotSignForAUser() throws Exception {
    expectUnauthenticated(
        me(token(BFF_KEY, BFF_ISSUER, UUID.randomUUID().toString(), keycloak("tai"))));
  }

  @Test
  void keycloakTokenIssuedToAnotherClientIsRefused() throws Exception {
    expectUnauthenticated(
        me(
            token(
                KEYCLOAK_KEY,
                KEYCLOAK_ISSUER,
                UUID.randomUUID().toString(),
                c -> c.claim("azp", "other-client"))));
  }

  @Test
  void bffServiceTokenMergesAGuestIntoAnAccount() throws Exception {
    String guest = guest();
    me(token(BFF_KEY, BFF_ISSUER, guest, c -> {})).andExpect(status().isOk());

    merge(internalToken(), guest, UUID.randomUUID().toString())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.outcome").value("MERGED"));
  }

  @Test
  void mergingAGuestThatNeverPlayedDoesNothing() throws Exception {
    merge(internalToken(), guest(), UUID.randomUUID().toString())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.outcome").value("NO_GUEST"));
  }

  @Test
  void guestAlreadyMergedIntoAnotherAccountIsAConflict() throws Exception {
    String guest = guest();
    me(token(BFF_KEY, BFF_ISSUER, guest, c -> {})).andExpect(status().isOk());
    merge(internalToken(), guest, UUID.randomUUID().toString()).andExpect(status().isOk());

    merge(internalToken(), guest, UUID.randomUUID().toString())
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("GUEST_ALREADY_MERGED"));
  }

  @Test
  void mergeRequestMustNameBothSubjects() throws Exception {
    merge(internalToken(), guest(), " ")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
  }

  @Test
  void mergeWithoutATokenIsUnauthenticated() throws Exception {
    expectUnauthenticated(
        mockMvc.perform(
            post("/internal/players/merge")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mergeBody(guest(), UUID.randomUUID().toString()))));
  }

  @Test
  void serviceTokenWithoutTheInternalScopeIsForbidden() throws Exception {
    expectForbidden(
        merge(
            token(BFF_KEY, BFF_ISSUER, SecurityConfiguration.INTERNAL_SUBJECT, c -> {}),
            guest(),
            UUID.randomUUID().toString()));
  }

  @Test
  void playersCannotCallInternalEndpoints() throws Exception {
    expectForbidden(
        merge(
            token(BFF_KEY, BFF_ISSUER, guest(), c -> c.claim("scope", "internal")),
            guest(),
            UUID.randomUUID().toString()));
    expectForbidden(
        merge(
            token(
                KEYCLOAK_KEY,
                KEYCLOAK_ISSUER,
                SecurityConfiguration.INTERNAL_SUBJECT,
                keycloak("tai").andThen(c -> c.claim("scope", "internal"))),
            guest(),
            UUID.randomUUID().toString()));
  }

  @Test
  void serviceTokenIsNotAPlayer() throws Exception {
    expectUnauthenticated(me(internalToken()));
  }

  private ResultActions merge(String token, String guestSubject, String userSubject)
      throws Exception {
    return mockMvc.perform(
        post("/internal/players/merge")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(mergeBody(guestSubject, userSubject)));
  }

  private static String mergeBody(String guestSubject, String userSubject) {
    return """
        {"guestSubject": "%s", "userSubject": "%s"}"""
        .formatted(guestSubject, userSubject);
  }

  private static String internalToken() {
    return token(
        BFF_KEY,
        BFF_ISSUER,
        SecurityConfiguration.INTERNAL_SUBJECT,
        c -> c.claim("scope", "internal"));
  }

  private static void expectForbidden(ResultActions result) throws Exception {
    result
        .andExpect(status().isForbidden())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }

  private ResultActions me(String token) throws Exception {
    return mockMvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
  }

  private static void expectUnauthenticated(ResultActions result) throws Exception {
    result
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
  }

  private static Consumer<JWTClaimsSet.Builder> keycloak(String username) {
    return c -> c.claim("azp", CLIENT_ID).claim("preferred_username", username);
  }

  private static String guest() {
    return "guest:" + UUID.randomUUID();
  }

  private static String token(
      RSAKey key, String issuer, String subject, Consumer<JWTClaimsSet.Builder> extra) {
    Instant now = Instant.now();
    JWTClaimsSet.Builder claims =
        new JWTClaimsSet.Builder()
            .issuer(issuer)
            .subject(subject)
            .issueTime(Date.from(now))
            .expirationTime(Date.from(now.plusSeconds(300)));
    extra.accept(claims);
    SignedJWT jwt =
        new SignedJWT(
            new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()).build(),
            claims.build());
    try {
      jwt.sign(new RSASSASigner(key));
    } catch (JOSEException e) {
      throw new IllegalStateException(e);
    }
    return jwt.serialize();
  }

  private static RSAKey rsaKey(String keyId) {
    try {
      return new RSAKeyGenerator(2048).keyID(keyId).generate();
    } catch (JOSEException e) {
      throw new IllegalStateException(e);
    }
  }

  private static HttpServer jwksServer() {
    try {
      HttpServer server =
          HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
      publish(server, "/keycloak", KEYCLOAK_KEY);
      publish(server, "/bff", BFF_KEY);
      server.start();
      return server;
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }

  private static void publish(HttpServer server, String path, RSAKey key) {
    byte[] body = new JWKSet(key.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
    server.createContext(
        path,
        exchange -> {
          exchange.getResponseHeaders().add("Content-Type", "application/json");
          exchange.sendResponseHeaders(200, body.length);
          try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
          }
        });
  }
}
