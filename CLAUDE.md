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

Flyway is currently **disabled** (`spring.flyway.enabled: false`). Database schema must be applied manually.

## Architecture

Spring Boot 4 / Java 21 REST API using **`JdbcTemplate`** directly — no JPA/ORM. Each domain is a flat package with three files:

- `*Controller.java` — `@RestController`, maps HTTP routes, delegates entirely to the repository
- `*Repository.java` — `@Repository`, holds all SQL via `JdbcTemplate`, owns a static `RowMapper`
- `dto/*.java` — Java records used as both request/response shapes

### Domains

| Package | Routes | Notes |
|---|---|---|
| `nflPlayers` | `GET /players/{id}`, `GET /players?name=` | `searchByName` uses `ILIKE %query%`, capped at 50 results |
| `nflTeams` | `GET /teams/{teamKey}` | `teamKey` is uppercased before lookup |
| `user` | `POST /login`, `POST /register` | Passwords stored/compared in plaintext — no hashing yet |

### Key design patterns

- Controllers return `ResponseEntity` by mapping `Optional` results from the repository.
- Repositories return `Optional<Dto>` for single-row queries and `List<Dto>` for multi-row queries.
- No service layer — business logic lives directly in repositories.
- `searchByName` in `NflPlayerRepository` is missing `sleeper_id` in its SELECT (unlike `findById`) — be aware when adding fields.
