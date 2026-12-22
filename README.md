# Haggle Master — The Market Courtroom

A single-player pixel-art web game about haggling at a Vietnamese market, built as a
**Java backend portfolio project**. Mom sends you shopping; every time you haggle, the stall turns
into a courtroom. Talk nonsense and a jury of cats laughs at you while the judge takes away a point
of dignity. Point out real flaws (it is late in the day, it is raining, there are flies on the fish)
and the fair price drops. Back home, overpaying or forgetting an item gets you scolded; haggling
well puts the change into your piggy bank.

<!-- Gameplay GIF goes here once the game is live. -->

Playable in **Vietnamese and English**. Guests can play without an account; signing in keeps
progress across devices.

## Architecture

```
Browser (Phaser 3 + TypeScript; holds only an HttpOnly SESSION cookie, never a token)
   │ HTTPS
Caddy ── game.<domain>/          static frontend
   │     game.<domain>/api/**    ─► BFF ─► Game Service
   │     auth.<domain>/          ─► Keycloak
   │
   ├─ BFF (Spring Cloud Gateway WebMVC, Spring Security OAuth2 Client, Spring Session on Redis)
   ├─ Game Service (Spring Boot modular monolith, Spring Modulith, JPA, Flyway) ─► PostgreSQL
   └─ Keycloak ─► PostgreSQL
```

Everything runs with Docker Compose on one 8 GB VPS; only Caddy exposes ports 80/443.

Game Service modules (boundaries verified by `ApplicationModules.verify()` in a test):

| Module | Responsibility |
|---|---|
| `market` | Generates a seeded day: time slot, weather, prices, stalls, vendors, shopping list, game clock |
| `rules` | Loads complaint rules from YAML and judges each complaint against the current context |
| `courtroom` | Haggling state machine: dignity, offers, counter-offers, purchase |
| `home` | Mom's verdict: scores the day, outcome, profit into the piggy bank |
| `player` | Guest and signed-in players, piggy bank, skills, stats, guest-to-account merge |
| `shop` | Skills and snacks bought with piggy-bank money |
| `shared` | Shared kernel (`Money`, `GameClock`, `PlayerId`), no business logic |

## Key decisions

- **Server decides everything.** Cost prices, fair-price thresholds, whether a complaint is valid,
  the in-game clock and the final verdict are computed on the server. The client only sends
  actions; thresholds and cost prices never reach the browser.
- **Modular monolith, not microservices.** One deployable fits a one-VPS budget, while Spring
  Modulith keeps module boundaries enforced and testable.
- **REST, not WebSocket.** Haggling is turn-based, so request/response is enough.
- **BFF + Keycloak.** OAuth2 Authorization Code with PKCE runs in the BFF; the browser never sees an
  access token. Guests get a JWT signed by the BFF, which the Game Service verifies through the
  BFF's JWKS endpoint, so both kinds of player go through the same resource-server path.
- **Rules are data.** Complaint rules live in YAML content files, not in code, so new rules need no
  code change.
- **Seeded randomness.** A day is generated from a seed, so any bug report can be replayed exactly.
- **No display text in the API.** The API returns ids, enum codes, numbers and line references; the
  client translates them. A missing translation in either language fails a test.
- **Money is integer VND**, always a multiple of 1,000; game time is minutes since midnight.

## Testing

| Part | What runs |
|---|---|
| Game Service | 232 JUnit 5 tests (AssertJ): price formula, rule engine, courtroom state machine, home scoring; 12 integration test classes on real PostgreSQL via Testcontainers, including a full-day playthrough |
| BFF | 12 tests, including login against a real Keycloak and Redis via Testcontainers |
| Frontend | 96 Vitest tests, ESLint, Prettier, type check |
| Architecture | Spring Modulith module verification |

CI (GitHub Actions) runs all of the above plus a Docker image build on every push and pull request.
After CI passes on `main`, a deploy workflow pushes both images to GitHub Container Registry
(tagged by commit SHA), builds the frontend and rolls the release out to the VPS over SSH, then
checks the public health endpoint.

## Measured so far

- Full production stack (6 containers) running locally behind Caddy: about 1.4 GB RAM in total.
- Images: Game Service 539 MB, BFF 505 MB (layered Spring Boot jar on Temurin 21 JRE).
- Load test on the production VPS: not run yet. Results will be added here once measured.

## Tech stack

Java 21, Spring Boot 4.2, Spring Modulith, Spring Data JPA, Flyway, PostgreSQL 18, Redis 8,
Spring Cloud Gateway, Keycloak 26, TypeScript, Vite, Phaser 3, Docker Compose, Caddy,
GitHub Actions, GHCR. Tests: JUnit 5, AssertJ, Testcontainers, Vitest.

## Running locally

Requires JDK 21, Node.js and Docker. Game content (YAML/JSON) and pixel art are kept outside this
repository and are passed in with `GAME_CONTENT_DIR` and `GAME_ART_DIR`.

```bash
# PostgreSQL, Redis and Keycloak for development (create infra/.env with your own values first)
docker compose -f infra/docker-compose.dev.yml --env-file infra/.env up -d --wait

# Backend tests (Docker is needed for Testcontainers)
cd backend/game-service && ./mvnw verify
cd backend/bff && ./mvnw verify

# Frontend
cd frontend && npm ci && npm test && npm run build
```

Production deployment (Compose file, Caddyfile, backup/restore and VPS bootstrap scripts) lives in
[`infra/`](infra/).
