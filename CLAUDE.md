# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Commands

```bash
# Build
./mvnw clean package

# Run (requires env vars — see below)
./mvnw spring-boot:run

# Run all tests
./mvnw test

# Run a single test class
./mvnw test -Dtest=StartOrBenchApiApplicationTests

# Run a single test method
./mvnw test -Dtest=ClassName#methodName
```

## Environment Variables

The app requires these to be set before running:

| Variable | Default | Description |
|---|---|---|
| `PGHOST` | `localhost` | Postgres host |
| `PGPORT` | `5432` | Postgres port |
| `PGDATABASE` | `startorbench` | Database name |
| `PGUSER` | `postgres` | Postgres username |
| `PGPASSWORD` | `postgres` | Postgres password |
| `JWTSECRET` | *(required)* | Base64-encoded 256-bit JWT signing key — no default, app will not start without this |
| `GOOGLE_CLIENT_ID` | *(empty)* | OAuth client ID checked as the audience on Google ID tokens for `POST /oauth/google` |
| `STATS_SERVICE_KEY` | *(required)* | High-entropy HMAC secret shared only with the Python stats/ML service, for `POST /service-auth/token` — no default, that endpoint will reject every request without it |

Flyway is **enabled** (`spring.flyway.enabled: true`, `baseline-on-migrate: true`). Schema lives in
`src/main/resources/db/migration/V1__*.sql` … `V18__*.sql` and applies automatically on startup —
don't hand-apply schema changes, add a new `V{n}__*.sql` migration instead.

`spring.profiles.active` defaults to `production` in **both** `application.yaml` and
`application-local.yaml`, so `SecurityConfig` (JWT-enforced) is what actually runs day to day.
`LocalSecurityConfig` (`@Profile("local")`, permits everything, no JWT filter) only activates if
something explicitly sets `SPRING_PROFILES_ACTIVE=local` — it's a manual opt-out, not the default.

## Architecture

Spring Boot 3.4.5 / Java 21 REST API using **`JdbcTemplate`** directly — no JPA/ORM. Each domain is a
flat package, typically:

- `*Controller.java` — `@RestController`, maps HTTP routes
- `*Repository.java` — `@Repository`, holds all SQL via `JdbcTemplate`, owns a static `RowMapper`
- `*Service.java` — optional; only where a route needs multi-repo orchestration or a transaction
  (e.g. `LeagueService` creates a league *and* its commissioner team in one `@Transactional` call).
  Simple CRUD routes skip the service layer and the controller calls the repository directly.
- `dto/*.java` — Java records used as both request/response shapes

SQL lives in `src/main/resources/sql/<package>/<methodName>.sql` and is loaded via `SqlLoader`
(`ClassPathResource("sql/" + path)`), not inlined in Java. All queries are parameterized (`?` /
named params) — no string-concatenated SQL anywhere in the codebase.

### Domains

| Package | Routes | Notes |
|---|---|---|
| `nflplayers` | `GET /players/{id}`, `GET /players?name=`, `GET /players/getAllActive[/…]` | `searchByName` uses `ILIKE %query%`, capped at 50 results |
| `nflteams` | `GET /teams/{teamKey}`, `GET /teams/{teamKey}/roster`, `GET /teams/{teamKey}/{position}` | `teamKey` is uppercased before lookup |
| `stats/season`, `stats/weekly` | `GET /stats/{season}/...`, `GET /stats/weekly/...`, `GET /stats/weekly/{season}/{week}/all` | Read-only, all public. The `/all` route returns every player's stats for one season/week in one call (bulk pull for model training) |
| `stats/projections` | `PUT /stats/projections/batch` | Model predictions + eval, from the Python stats/ML service. `hasRole('SERVICE')` only — see Service auth below |
| `serviceauth` | `POST /service-auth/token` | Public; exchanges an HMAC-signed timestamp for a short-lived SERVICE-role JWT — see Service auth below |
| `users` | `POST /login`, `POST /register`, `POST /oauth/google`, `GET /user/{userId}`, `PUT /user/update/{userId}` | Passwords are BCrypt-hashed (`PasswordEncoder`); Google OAuth creates/links an account via `google_subject` |
| `fantasy/leagues` | `GET /fantasy/leagues/{id}`, `POST /fantasy/leagues/create` | `update`, `invite`, and `DELETE` are unimplemented stubs (`return null` — TODO) |
| `fantasy/rosters` | `GET /fantasy/rosters/{id}`, `?rosterId=`, `/{userId}/{teamId}`, `?userId=`, `?userId=&leagueId=` | See authorization model below |
| `fantasy/teamsinfo` | `GET /fantasy/teams/{userTeamId}`, `?userId=`, `POST /fantasy/teams/standings/batch` | Batch endpoint upserts 3rd-party weekly standings, all-or-nothing via `@Transactional` |
| `fantasy/trades` | `POST /trades/request/{leagueId}` | Unimplemented stub (`return null` — TODO) |
| `fantasy/ruleset` | *(no controller)* | `RulesetV1`/`RulesetPresets`/`ScoringEngine` — shared scoring/roster config used by `LeagueService` |

### Key design patterns

- Controllers return `ResponseEntity` by mapping `Optional` results from the repository.
- Repositories return `Optional<Dto>` for single-row queries and `List<Dto>` for multi-row queries.
- Auth: `JwtAuthenticationFilter` validates the bearer token and sets the JWT subject (a userId
  string) as the Spring Security principal. Roles come from the JWT `roles` claim
  (`USER`/`ADMIN`/`SERVICE`, seeded in `V4__create_roles.sql`) and are prefixed `ROLE_` for
  `hasRole(...)` checks.
- **Ownership isn't uniform** — two patterns coexist depending on whether a resource belongs to one
  user or is shared:
  - Single-owner resources (e.g. `PUT /user/update/{userId}`) use
    `@PreAuthorize("hasRole('ADMIN') or #userId.toString() == principal")`.
  - League-scoped resources (rosters, teams) use `TeamInfoRepository.isLeagueMate(userId, teamId)` /
    `isLeagueMember(userId, leagueId)` — referenced directly in `@PreAuthorize`/`@PostAuthorize` SpEL
    as `@teamInfoRepository.isLeagueMate(...)` — so any member of a league can view its rosters/teams,
    not just the owner. Endpoints that aggregate a user's data *across all their leagues* (no single
    `leagueId` to scope by, e.g. `GET /fantasy/rosters?userId=`) stay self/ADMIN-only, since opening
    those to "any league mate" would leak data from leagues the caller isn't actually in.
  - When adding a new endpoint scoped to a league resource, prefer wiring it into this existing
    `isLeagueMate`/`isLeagueMember` check rather than inventing a new ownership rule.
- Method security (`@PreAuthorize`/`@PostAuthorize`) is the enforcement layer for per-resource
  ownership; `SecurityConfig`'s URL rules only handle coarse role/auth requirements. Both are needed —
  URL rules alone can't express "is this the right user's data."

### Service auth (Python stats/ML service)

The Python service isn't a user — it has no `users` row and must never authenticate like one.
- `POST /service-auth/token` (`serviceauth` package, `permitAll()`): the service sends
  `{timestamp, signature}` where `signature = HMAC-SHA256(STATS_SERVICE_KEY, String(timestamp))`,
  hex-encoded. `ServiceAuthService` recomputes the HMAC independently (`MessageDigest.isEqual`,
  constant-time) and rejects on mismatch or if the timestamp is outside `service-auth.tolerance-ms`
  (30s) — the raw secret never crosses the wire, only a signature that's useless once stale. On
  success it mints a JWT via `JwtUtil.generateToken(subject, roles, expirationMsOverride)` with
  `sub: "stats-service"`, `roles: ["SERVICE"]`, and the short `jwt.service-expiration-ms` expiry
  (separate from the normal 24h user-token expiry).
- `PUT /stats/projections/batch` (`stats/projections` package) is locked to `hasRole('SERVICE')` —
  never `ADMIN`, never a `#userId == principal` check, since there's no such user. It upserts
  `nfl_player_projected_stats` rows; the SQL (`sql/upserts/nfl_player_projections.sql`) uses
  `coalesce(excluded.x, table.x)` so a row that sets only `projPoints` (predicting next week) never
  clobbers an `actualPoints` value written later, and vice versa — one endpoint serves both writes.
- Known limitation (accepted by design, not a gap to silently fix): a captured signature *is*
  replayable within the 30s tolerance window — there's no nonce store. TLS plus the short window is
  the accepted tradeoff.

### Third-party provider clients (`thirdparty` package)

Outbound HTTP calls (importing a user's team from Sleeper/ESPN/etc — the team lives on that
provider's site, not ours) use `RestClient`, not `RestTemplate` or `WebClient`: it's synchronous
(matches this app's stack — there's no reactive/webflux anywhere), and ships in
`spring-boot-starter-web` already, so no new dependency. `config/RestClientConfig.java` provides a
shared `RestClient.Builder` bean with explicit connect/read timeouts — there's no other outbound
call anywhere else in the app to inherit sane timeout defaults from, so a provider client must set
its own.

Each provider (`"SLEEPER"`, `"ESPN"`, ...) implements `thirdparty/FantasyProviderClient` and is
picked up automatically by `FantasyProviderClientFactory` (Spring injects every implementation into
a `List<FantasyProviderClient>`, no switch statement to maintain). `providerName()` must match
`fantasy_leagues.provider`. Implementations translate that provider's own JSON into the neutral
`thirdparty/dto/Imported*Dto` records — the service/repository layers above this boundary never see
provider-specific shapes.

**The DB schema already anticipates this feature** — built out further than any Java code that uses
it yet:
- `fantasy_leagues.provider` / `external_id`, `fantasy_team_info.provider_team_id` — the
  provider/external-id columns this whole feature keys off.
- `nfl_player_id_link` — cross-reference table from our internal `player_id` to every provider's own
  player id (`sleeper_id`, `espn_id`, `yahoo_id`, ...), indexed per provider. This is how a
  provider's roster gets translated to our internal player UUIDs.
- `sql/upserts/fantasy_leagues_import.sql` — a full transactional import script (insert league →
  look up id → unlink stale team → per team: upsert team, clear roster, insert roster) already
  written, not yet called by any Java code. Whoever builds the actual import flow should use this
  file rather than writing new SQL for it.
- `sql/upserts/fantasy_rosters_daily.sql` — same idea for a future scheduled daily roster refresh;
  needs `@EnableScheduling`, which doesn't exist in the app yet.
- ESPN specifically needs per-user cookie auth for private leagues (`users.espn_swid`/`espn_s2`,
  already in the schema, unused) — Sleeper's API is public/keyless, so a Sleeper client is the
  simpler first implementation.

As of this writing, only the interface/factory/config scaffolding above exists — no concrete
provider client, no import controller/service, and no real HTTP call happens anywhere yet.
