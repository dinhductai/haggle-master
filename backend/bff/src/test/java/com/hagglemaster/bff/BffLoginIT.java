package com.hagglemaster.bff;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import dasniko.testcontainers.keycloak.KeycloakContainer;
import jakarta.ws.rs.core.Response;
import java.io.IOException;
import java.io.OutputStream;
import java.net.CookieHandler;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.HttpCookie;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.keycloak.admin.client.resource.RealmResource;
import org.keycloak.representations.idm.ClientRepresentation;
import org.keycloak.representations.idm.CredentialRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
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
 * Sign-in through a real Keycloak that imports {@code infra/keycloak/realm-hagglemaster.json}. The
 * test plays the browser: it follows each redirect by hand and fills in Keycloak's login form, so
 * every hop of Authorization Code + PKCE is checked. game-service is a fake that records what it
 * receives.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "management.server.port=0",
      // A real browser on http://localhost would not send a Secure cookie back either.
      "server.servlet.session.cookie.secure=false",
      "bff.issuer=http://bff.test",
      "spring.security.oauth2.client.registration.keycloak.client-secret=" + BffLoginIT.SECRET
    })
@Testcontainers
class BffLoginIT {

  static final String SECRET = "test-client-secret";
  private static final String REALM = "hagglemaster";
  private static final String PASSWORD = "Test-" + UUID.randomUUID();

  @Container
  static final KeycloakContainer KEYCLOAK =
      new KeycloakContainer("keycloak/keycloak:26.8.3")
          .withRealmImportFile("keycloak/realm-hagglemaster.json")
          .withEnv("BFF_CLIENT_SECRET", SECRET);

  @Container
  @ServiceConnection(name = "redis")
  static final GenericContainer<?> REDIS =
      new GenericContainer<>("redis:8.8.5").withExposedPorts(6379);

  private static final BlockingQueue<Received> RECEIVED = new LinkedBlockingQueue<>();
  private static final AtomicInteger MERGE_STATUS = new AtomicInteger(200);
  private static final HttpServer GAME_SERVICE = fakeGameService();

  @LocalServerPort private int port;

  private final CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
  private final HttpClient browser =
      HttpClient.newBuilder()
          .cookieHandler(new LocalhostIsSecure(cookies))
          .followRedirects(HttpClient.Redirect.NEVER)
          .build();

  @DynamicPropertySource
  static void endpoints(DynamicPropertyRegistry registry) {
    registry.add(
        "bff.game-service-uri", () -> "http://127.0.0.1:" + GAME_SERVICE.getAddress().getPort());
    registry.add("spring.security.oauth2.client.provider.keycloak.issuer-uri", BffLoginIT::issuer);
  }

  @AfterAll
  static void stop() {
    GAME_SERVICE.stop(0);
  }

  @BeforeEach
  void allowThisBffAndReset() {
    RECEIVED.clear();
    MERGE_STATUS.set(200);
    RealmResource realm = KEYCLOAK.getKeycloakAdminClient().realm(REALM);
    ClientRepresentation bff = realm.clients().findByClientId("bff").getFirst();
    String redirect = base() + "/login/oauth2/code/keycloak";
    if (!bff.getRedirectUris().contains(redirect)) {
      List<String> redirects = new ArrayList<>(bff.getRedirectUris());
      redirects.add(redirect);
      bff.setRedirectUris(redirects);
      bff.getAttributes()
          .merge("post.logout.redirect.uris", base() + "/", (old, add) -> old + "##" + add);
      realm.clients().get(bff.getId()).update(bff);
    }
  }

  @Test
  void realmFileFallsBackToDevOriginsWhenNoneAreSet() {
    // The container sets neither GAME_ORIGIN nor BFF_DIRECT_ORIGIN, so the import uses the
    // defaults.
    ClientRepresentation bff =
        KEYCLOAK.getKeycloakAdminClient().realm(REALM).clients().findByClientId("bff").getFirst();
    assertThat(bff.getRedirectUris())
        .contains(
            "http://localhost:5180/login/oauth2/code/keycloak",
            "http://localhost:8090/login/oauth2/code/keycloak")
        .noneMatch(uri -> uri.contains("${"));
    assertThat(bff.getAttributes().get("post.logout.redirect.uris"))
        .startsWith("http://localhost:5180/##http://localhost:8090/");
  }

  @Test
  void guestSignsInHasProgressMergedThenSignsOut() throws Exception {
    String userId = createUser("tai-" + suffix());
    String username =
        KEYCLOAK
            .getKeycloakAdminClient()
            .realm(REALM)
            .users()
            .get(userId)
            .toRepresentation()
            .getUsername();
    send(get("/api/me"));
    String guest = decodeBff(received("/api/me").bearer()).getSubject();
    String guestSession = cookie("SESSION");

    // 1. The game sends the player to the BFF, which redirects to Keycloak with PKCE.
    HttpResponse<String> start = send(get("/oauth2/authorization/keycloak?ui_locales=vi"));
    assertThat(start.statusCode()).isEqualTo(302);
    String authorize = location(start);
    assertThat(authorize)
        .startsWith(issuer() + "/protocol/openid-connect/auth")
        .contains("ui_locales=vi", "code_challenge=", "code_challenge_method=S256");

    // 2. Keycloak shows its login page in Vietnamese; the player fills it in.
    HttpResponse<String> loginPage = send(HttpRequest.newBuilder(URI.create(authorize)).GET());
    assertThat(loginPage.body()).contains("lang=\"vi\"");
    HttpResponse<String> callback =
        send(
            HttpRequest.newBuilder(URI.create(formAction(loginPage.body())))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(form(Map.of("username", username, "password", PASSWORD))));
    assertThat(callback.statusCode()).isEqualTo(302);
    assertThat(location(callback)).startsWith(base() + "/login/oauth2/code/keycloak?");

    // 3. Back at the BFF: tokens stay here, the session gets a new id, the guest is merged.
    HttpResponse<String> signedIn =
        send(HttpRequest.newBuilder(URI.create(location(callback))).GET());
    assertThat(signedIn.statusCode()).isEqualTo(302);
    assertThat(location(signedIn)).isEqualTo("/");
    assertThat(signedIn.headers().allValues("Set-Cookie"))
        .noneMatch(c -> c.contains("access_token") || c.contains("id_token"));
    String userSession = cookie("SESSION");
    assertThat(userSession).isNotEqualTo(guestSession);
    assertThat(sessionTtl(userSession))
        .isBetween(Duration.ofDays(7).minusMinutes(5).toSeconds(), Duration.ofDays(7).toSeconds());

    Received merge = received("/internal/players/merge");
    Jwt service = decodeBff(merge.bearer());
    assertThat(service.getSubject()).isEqualTo("hagglemaster-bff");
    assertThat(service.getClaimAsString("scope")).isEqualTo("internal");
    assertThat(merge.body())
        .contains("\"guestSubject\":\"" + guest + "\"", "\"userSubject\":\"" + userId + "\"");

    // 4. The game now plays as the account, with the Keycloak access token.
    send(get("/api/me"));
    Jwt user = decodeKeycloak(received("/api/me").bearer());
    assertThat(user.getSubject()).isEqualTo(userId);
    assertThat(user.getClaimAsString("azp")).isEqualTo("bff");
    assertThat(user.getClaimAsString("preferred_username")).isEqualTo(username);
    assertThat(RECEIVED).noneMatch(r -> r.path().equals("/internal/players/merge"));

    // 5. Sign-out needs the CSRF token, ends the Keycloak session, then a new guest starts.
    assertThat(send(post("/logout")).statusCode()).isEqualTo(403);
    HttpResponse<String> logout =
        send(post("/logout").header("X-XSRF-TOKEN", cookie("XSRF-TOKEN")));
    assertThat(logout.statusCode()).isEqualTo(302);
    String endSession = location(logout);
    assertThat(endSession)
        .startsWith(issuer() + "/protocol/openid-connect/logout")
        .contains("id_token_hint=", "post_logout_redirect_uri=");
    HttpResponse<String> backHome = send(HttpRequest.newBuilder(URI.create(endSession)).GET());
    assertThat(backHome.statusCode()).isEqualTo(302);
    assertThat(location(backHome)).isEqualTo(base() + "/");

    send(get("/api/me"));
    String newGuest = decodeBff(received("/api/me").bearer()).getSubject();
    assertThat(newGuest).startsWith("guest:").isNotEqualTo(guest);
  }

  @Test
  void failedMergeStillSignsInAndIsRetriedOnTheNextRequest() throws Exception {
    String userId = createUser("lan-" + suffix());
    String username =
        KEYCLOAK
            .getKeycloakAdminClient()
            .realm(REALM)
            .users()
            .get(userId)
            .toRepresentation()
            .getUsername();
    send(get("/api/me"));
    String guest = decodeBff(received("/api/me").bearer()).getSubject();
    MERGE_STATUS.set(503);

    signIn(username);
    assertThat(received("/internal/players/merge").body()).contains(guest);

    MERGE_STATUS.set(200);
    send(get("/api/me"));
    assertThat(received("/internal/players/merge").body()).contains(guest, userId);
    assertThat(decodeKeycloak(received("/api/me").bearer()).getSubject()).isEqualTo(userId);

    send(get("/api/me"));
    assertThat(received("/api/me").path()).isEqualTo("/api/me");
    assertThat(RECEIVED).isEmpty();

    // The game signs out with fetch, which cannot follow a redirect to Keycloak.
    HttpResponse<String> logout =
        send(
            post("/logout")
                .header("Accept", "application/json")
                .header("X-XSRF-TOKEN", cookie("XSRF-TOKEN")));
    assertThat(logout.statusCode()).isEqualTo(200);
    assertThat(logout.body())
        .startsWith("{\"redirectUrl\":\"" + issuer() + "/protocol/openid-connect/logout?");
  }

  private void signIn(String username) throws Exception {
    String authorize = location(send(get("/oauth2/authorization/keycloak")));
    HttpResponse<String> loginPage = send(HttpRequest.newBuilder(URI.create(authorize)).GET());
    HttpResponse<String> callback =
        send(
            HttpRequest.newBuilder(URI.create(formAction(loginPage.body())))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(form(Map.of("username", username, "password", PASSWORD))));
    HttpResponse<String> signedIn =
        send(HttpRequest.newBuilder(URI.create(location(callback))).GET());
    assertThat(location(signedIn)).isEqualTo("/");
  }

  /** A user with a complete profile, so Keycloak asks nothing more after the password. */
  private static String createUser(String username) {
    UserRepresentation user = new UserRepresentation();
    user.setUsername(username);
    user.setEmail(username + "@example.test");
    user.setFirstName("Test");
    user.setLastName("Player");
    user.setEmailVerified(true);
    user.setEnabled(true);
    CredentialRepresentation password = new CredentialRepresentation();
    password.setType(CredentialRepresentation.PASSWORD);
    password.setValue(PASSWORD);
    password.setTemporary(false);
    user.setCredentials(List.of(password));
    try (Response created = KEYCLOAK.getKeycloakAdminClient().realm(REALM).users().create(user)) {
      assertThat(created.getStatus()).isEqualTo(201);
      String path = created.getLocation().getPath();
      return path.substring(path.lastIndexOf('/') + 1);
    }
  }

  private long sessionTtl(String cookieValue) throws Exception {
    String id = new String(Base64.getDecoder().decode(cookieValue), StandardCharsets.UTF_8);
    String ttl =
        REDIS
            .execInContainer("redis-cli", "ttl", "hagglemaster:session:sessions:" + id)
            .getStdout()
            .strip();
    return Long.parseLong(ttl);
  }

  private static String issuer() {
    return KEYCLOAK.getAuthServerUrl() + "/realms/" + REALM;
  }

  private Jwt decodeBff(String token) {
    return NimbusJwtDecoder.withJwkSetUri(base() + "/internal/jwks.json").build().decode(token);
  }

  private static Jwt decodeKeycloak(String token) {
    return NimbusJwtDecoder.withIssuerLocation(issuer()).build().decode(token);
  }

  private String cookie(String name) {
    return cookies.getCookieStore().get(URI.create(base())).stream()
        .filter(c -> c.getName().equals(name))
        .map(HttpCookie::getValue)
        .findFirst()
        .orElseThrow(() -> new AssertionError("No cookie " + name));
  }

  private static String formAction(String html) {
    Matcher m = Pattern.compile("id=\"kc-form-login\"[^>]*?action=\"([^\"]+)\"").matcher(html);
    assertThat(m.find()).as("Keycloak login form").isTrue();
    return m.group(1).replace("&amp;", "&");
  }

  private static HttpRequest.BodyPublisher form(Map<String, String> fields) {
    StringBuilder body = new StringBuilder();
    fields.forEach(
        (k, v) ->
            body.append(body.isEmpty() ? "" : "&")
                .append(k)
                .append('=')
                .append(URLEncoder.encode(v, StandardCharsets.UTF_8)));
    return HttpRequest.BodyPublishers.ofString(body.toString());
  }

  private static String location(HttpResponse<?> response) {
    return response.headers().firstValue("Location").orElseThrow();
  }

  private HttpRequest.Builder get(String path) {
    return HttpRequest.newBuilder(URI.create(base() + path)).GET();
  }

  private HttpRequest.Builder post(String path) {
    return HttpRequest.newBuilder(URI.create(base() + path))
        .POST(HttpRequest.BodyPublishers.noBody());
  }

  private HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
    return browser.send(
        request.timeout(Duration.ofSeconds(20)).build(), HttpResponse.BodyHandlers.ofString());
  }

  /** localhost, not 127.0.0.1: the redirect URI and the cookies are tied to this host name. */
  private String base() {
    return "http://localhost:" + port;
  }

  private static String suffix() {
    return UUID.randomUUID().toString().substring(0, 8);
  }

  private static Received received(String path) throws InterruptedException {
    Received received = RECEIVED.poll(10, TimeUnit.SECONDS);
    assertThat(received).as("request to " + path).isNotNull();
    assertThat(received.path()).isEqualTo(path);
    return received;
  }

  /**
   * Browsers treat http://localhost as a secure context and send Secure cookies to it, which
   * Keycloak's login cookies are; {@link CookieManager} alone would hold them back over http.
   */
  private static final class LocalhostIsSecure extends CookieHandler {

    private final CookieManager store;

    LocalhostIsSecure(CookieManager store) {
      this.store = store;
    }

    @Override
    public Map<String, List<String>> get(URI uri, Map<String, List<String>> headers)
        throws IOException {
      URI asSecure =
          "localhost".equals(uri.getHost())
              ? URI.create(uri.toString().replaceFirst("^http:", "https:"))
              : uri;
      return store.get(asSecure, headers);
    }

    @Override
    public void put(URI uri, Map<String, List<String>> headers) throws IOException {
      store.put(uri, headers);
    }
  }

  record Received(String path, Map<String, List<String>> headers, String body) {

    String bearer() {
      List<String> values = headers.get("Authorization");
      assertThat(values).as("Authorization header").hasSize(1);
      return values.getFirst().substring("Bearer ".length());
    }
  }

  private static HttpServer fakeGameService() {
    try {
      HttpServer server =
          HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
      server.createContext(
          "/",
          exchange -> {
            String path = exchange.getRequestURI().getPath();
            RECEIVED.add(
                new Received(
                    path,
                    Map.copyOf(exchange.getRequestHeaders()),
                    new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
            int status = path.equals("/internal/players/merge") ? MERGE_STATUS.get() : 200;
            byte[] reply = "{\"ok\":true}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, reply.length);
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
