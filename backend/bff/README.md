# bff

Backend-for-Frontend of Haggle Master: Spring Cloud Gateway Server WebMVC, Spring Security and
Spring Session in Redis. The browser only talks to the BFF and only holds the HttpOnly `SESSION`
cookie; tokens never leave the server.

- `/api/**` is forwarded to game-service. A guest gets a short-lived JWT signed by the BFF
  (`sub = guest:<uuid>`); the browser's own `Authorization` and `Cookie` headers are dropped.
- `GET /internal/jwks.json` publishes the public key game-service verifies guest tokens with.
- Requests that change data need the CSRF token: cookie `XSRF-TOKEN`, header `X-XSRF-TOKEN`.

Run locally (Redis from `infra/docker-compose.dev.yml`, game-service on 8081):

```
set -a; . ../../infra/.env; set +a
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

`./mvnw verify` runs the tests (Docker needed for Testcontainers).
