package com.hagglemaster.bff;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * The BFF in front of a fake game-service (a JDK HTTP server that records what it receives), with
 * sessions in a real Redis. Requests go over real HTTP so cookie attributes are what a browser
 * gets.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "management.server.port=0")
@Testcontainers
class BffGuestIT {

  private static final String ISSUER = "http://bff.test";

  @Container
  @ServiceConnection(name = "redis")
  static final GenericContainer<?> REDIS =
      new GenericContainer<>("redis:8.8.5").withExposedPorts(6379);

  private static final BlockingQueue<Received> RECEIVED = new LinkedBlockingQueue<>();
  private static final HttpServer GAME_SERVICE = fakeGameService();

  private final HttpClient http = HttpClient.newHttpClient();

  @LocalServerPort private int port;

  @DynamicPropertySource
  static void downstream(DynamicPropertyRegistry registry) {
    registry.add(
        "bff.game-service-uri", () -> "http://127.0.0.1:" + GAME_SERVICE.getAddress().getPort());
    registry.add("bff.issuer", () -> ISSUER);
    registry.add(
        "spring.security.oauth2.client.provider.keycloak.issuer-uri",
        BffGuestIT::fakeIdentityIssuer);
  }

  @AfterAll
  static void stop() {
    GAME_SERVICE.stop(0);
  }

  @BeforeEach
  void clear() {
    RECEIVED.clear();
  }

  @Test
  void firstApiRequestStartsAGuestSessionInAnHttpOnlyCookie() throws Exception {
    HttpResponse<String> response = send(get("/api/me"));

    assertThat(response.statusCode()).isEqualTo(200);
    String cookie = setCookie(response, "SESSION").orElseThrow();
    assertThat(cookie).contains("HttpOnly", "SameSite=Lax", "Secure", "Max-Age=2592000");
    Jwt token = decode(received().bearer());
    assertThat(token.getSubject()).startsWith("guest:");
    assertThat(token.getClaimAsString("iss")).isEqualTo(ISSUER);
    assertThat(Duration.between(token.getIssuedAt(), token.getExpiresAt()))
        .isEqualTo(Duration.ofMinutes(5));
  }

  @Test
  void theSameSessionIsTheSameGuest() throws Exception {
    String session = cookieValue(send(get("/api/me")), "SESSION");
    String first = decode(received().bearer()).getSubject();

    send(get("/api/me").header("Cookie", "SESSION=" + session));
    String again = decode(received().bearer()).getSubject();
    send(get("/api/me"));
    String stranger = decode(received().bearer()).getSubject();

    assertThat(again).isEqualTo(first);
    assertThat(stranger).isNotEqualTo(first);
  }

  @Test
  void browserCredentialsNeverReachGameService() throws Exception {
    send(
        get("/api/me")
            .header("Authorization", "Bearer forged")
            .header("X-Dev-Subject", "guest:someone-else")
            .header("Cookie", "SESSION=unknown; other=1"));

    Received received = received();
    assertThat(received.bearer()).isNotEqualTo("forged");
    assertThat(decode(received.bearer()).getSubject()).startsWith("guest:");
    assertThat(received.headers()).doesNotContainKeys("Cookie", "X-dev-subject");
  }

  @Test
  void postWithoutCsrfTokenIsRefused() throws Exception {
    HttpResponse<String> response =
        send(request("/api/days").POST(HttpRequest.BodyPublishers.noBody()));

    assertThat(response.statusCode()).isEqualTo(403);
    assertThat(response.headers().firstValue("Content-Type"))
        .hasValueSatisfying(v -> assertThat(v).startsWith("application/problem+json"));
    assertThat(response.body()).contains("\"code\":\"FORBIDDEN\"");
    assertThat(RECEIVED.poll(300, TimeUnit.MILLISECONDS)).isNull();
  }

  @Test
  void postWithCsrfTokenIsForwarded() throws Exception {
    HttpResponse<String> first = send(get("/api/me"));
    String session = cookieValue(first, "SESSION");
    String csrf = cookieValue(first, "XSRF-TOKEN");
    received();

    HttpResponse<String> response =
        send(
            request("/api/days")
                .header("Cookie", "SESSION=" + session + "; XSRF-TOKEN=" + csrf)
                .header("X-XSRF-TOKEN", csrf)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"x\":1}")));

    assertThat(response.statusCode()).isEqualTo(200);
    Received received = received();
    assertThat(received.method()).isEqualTo("POST");
    assertThat(received.path()).isEqualTo("/api/days");
    assertThat(received.body()).isEqualTo("{\"x\":1}");
  }

  @Test
  void healthNeedsNoSessionAndCreatesNone() throws Exception {
    HttpResponse<String> response = send(get("/api/health"));

    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(setCookie(response, "SESSION")).isEmpty();
    assertThat(received().headers()).doesNotContainKey("Authorization");
  }

  @Test
  void jwksPublishesThePublicKeyOnly() throws Exception {
    HttpResponse<String> response = send(get("/internal/jwks.json"));

    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(response.body()).contains("\"kty\":\"RSA\"", "\"n\":", "\"e\":");
    assertThat(response.body()).doesNotContain("\"d\":", "\"p\":", "\"q\":");
  }

  private Jwt decode(String token) {
    return NimbusJwtDecoder.withJwkSetUri(base() + "/internal/jwks.json").build().decode(token);
  }

  private HttpRequest.Builder get(String path) {
    return request(path).GET();
  }

  private HttpRequest.Builder request(String path) {
    return HttpRequest.newBuilder(URI.create(base() + path)).timeout(Duration.ofSeconds(10));
  }

  private HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
    return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
  }

  private String base() {
    return "http://127.0.0.1:" + port;
  }

  private static Optional<String> setCookie(HttpResponse<?> response, String name) {
    return response.headers().allValues("Set-Cookie").stream()
        .filter(c -> c.startsWith(name + "="))
        .findFirst();
  }

  private static String cookieValue(HttpResponse<?> response, String name) {
    String cookie = setCookie(response, name).orElseThrow();
    return cookie.substring(name.length() + 1, cookie.indexOf(';'));
  }

  private static Received received() throws InterruptedException {
    Received received = RECEIVED.poll(5, TimeUnit.SECONDS);
    assertThat(received).as("request forwarded to game-service").isNotNull();
    return received;
  }

  record Received(String method, String path, Map<String, List<String>> headers, String body) {

    String bearer() {
      List<String> values = headers.get("Authorization");
      assertThat(values).as("Authorization header").hasSize(1);
      assertThat(values.getFirst()).startsWith("Bearer ");
      return values.getFirst().substring("Bearer ".length());
    }
  }

  /** Guests never meet Keycloak, but the BFF reads its OpenID configuration at startup. */
  private static String fakeIdentityIssuer() {
    return "http://127.0.0.1:" + GAME_SERVICE.getAddress().getPort() + "/realms/test";
  }

  private static HttpServer fakeGameService() {
    try {
      HttpServer server =
          HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
      server.createContext(
          "/",
          exchange -> {
            String body =
                new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            RECEIVED.add(
                new Received(
                    exchange.getRequestMethod(),
                    exchange.getRequestURI().getPath(),
                    Map.copyOf(exchange.getRequestHeaders()),
                    body));
            byte[] reply = "{\"ok\":true}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, reply.length);
            try (OutputStream out = exchange.getResponseBody()) {
              out.write(reply);
            }
          });
      server.createContext(
          "/realms/test/.well-known/openid-configuration",
          exchange -> {
            String issuer = "http://127.0.0.1:" + server.getAddress().getPort() + "/realms/test";
            byte[] reply =
                ("{\"issuer\":\"%1$s\",\"authorization_endpoint\":\"%1$s/auth\","
                        + "\"token_endpoint\":\"%1$s/token\",\"jwks_uri\":\"%1$s/certs\","
                        + "\"response_types_supported\":[\"code\"],"
                        + "\"subject_types_supported\":[\"public\"],"
                        + "\"id_token_signing_alg_values_supported\":[\"RS256\"]}")
                    .formatted(issuer)
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, reply.length);
            try (OutputStream out = exchange.getResponseBody()) {
              out.write(reply);
            }
          });
      server.start();
      return server;
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }
}
