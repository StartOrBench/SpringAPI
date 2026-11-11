# StartOrBenchAPI

StartOrBenchAPI is the Spring Boot backend for Start or Bench, a fantasy football application developed as a senior capstone project. The API handles user authentication, NFL player, team, stats and injury data, Sleeper/ESPN league import, and fantasy league management (drafts, lineups, trades, schedules and weekly scoring).

The project is currently in pre-alpha development and is intended to run locally.

## Technology stack

| Area | Technology |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 3.4.5 |
| HTTP API | Spring Web MVC |
| Database access | Spring JDBC |
| Database | PostgreSQL |
| Schema migrations | Flyway |
| Authentication | Spring Security and JWT |
| API documentation | Springdoc OpenAPI and Swagger UI |
| Build tool | Maven Wrapper |

## Prerequisites

- Java 21 or later
- PostgreSQL running locally or accessible over the network
- A PostgreSQL database for the application

A separate Maven installation is not required because the repository includes the Maven Wrapper.

## Configuration

The application reads the following environment variables:

| Variable | Required | Default | Description |
|---|---:|---|---|
| `PGHOST` | No | `localhost` | PostgreSQL server host |
| `PGPORT` | No | `5432` | PostgreSQL server port |
| `PGDATABASE` | No | `startorbench` | PostgreSQL database name |
| `PGUSER` | No | `postgres` | PostgreSQL username |
| `PGPASSWORD` | No | `postgres` | PostgreSQL password |
| `JWTSECRET` | Yes | None | Base64-encoded secret used to sign JWTs |
| `GOOGLE_CLIENT_ID` | Yes for Google login | None | Google web client ID used to verify ID-token audience |
| `STATS_SERVICE_KEY` | Yes for the Python service | None | Shared HMAC secret the Python stats/ML service uses to get a SERVICE token from `POST /service-auth/token`. Without it every service request is rejected |

Generate a suitable development JWT secret with:

```bash
openssl rand -base64 32
```

Keep this value in your local environment or IDE run configuration. Do not commit JWT secrets or database credentials to source control.

## Running locally

### Terminal

From the `springapi` directory, set the required secret and start the application:

```bash
export JWTSECRET="<generated-secret>"
export GOOGLE_CLIENT_ID="<your-google-web-client-id>"
export STATS_SERVICE_KEY="<shared-service-secret>"   # only needed if the Python service will call the API
./mvnw spring-boot:run
```

If your PostgreSQL connection differs from the defaults, set the relevant `PG*` environment variables before starting the application.

### IntelliJ IDEA

1. Open the `springapi` directory as a Maven project.
2. Open **Run > Edit Configurations**.
3. Select the `StartOrBenchApiApplication` run configuration.
4. Add `JWTSECRET`, `GOOGLE_CLIENT_ID`, `STATS_SERVICE_KEY`, and any required `PG*` variables under **Environment variables**.
5. Run `StartOrBenchApiApplication`.

At startup, Flyway automatically applies the migrations under `src/main/resources/db/migration`.

## API documentation

After the application starts, Swagger UI is available at:

<http://localhost:8080/swagger-ui/index.html>

The OpenAPI specification is available at:

<http://localhost:8080/v3/api-docs>

Swagger is the authoritative reference for current request fields and response shapes.

## Authentication

Register an account with:

```http
POST /register
```

Log in using a username or email and password, or with a Google ID token:

```http
POST /login
POST /oauth/google
```

A successful login returns an application JWT. Send it with every protected request:

```http
Authorization: Bearer <JWT>
```

The security filter validates the JWT and exposes its subject as the authenticated user's ID. Roles (`USER`, `ADMIN`, `SERVICE`) come from the token's `roles` claim.

Only the sign-in routes (`/login`, `/register`, `/oauth/google`, `/service-auth/token`) and the Swagger docs are open. **Every other route, including NFL player, team and stats reads, needs a valid token.** Per-resource rules (for example, only league members can see a league's rosters, and only the commissioner can change league settings) are enforced on top of that.

### Service authentication (Python stats/ML service)

The Python pipeline is not a user. It gets a short-lived (5-minute) `SERVICE` token from `POST /service-auth/token` by sending `{timestamp, signature}`, where `signature` is the hex HMAC-SHA256 of the timestamp keyed with `STATS_SERVICE_KEY`. Timestamps more than 30 seconds off are rejected. The batch write routes (`.../batch`, weekly settlement, projections) and everything under `/ml-service` accept **only** a `SERVICE` token; user and admin tokens get 403.

## Endpoint groups

| Route group | Purpose | Who can call it |
|---|---|---|
| `/register`, `/login`, `/oauth/google` | Account creation and sign-in | Anyone |
| `/user` | View and update your own profile | The user or an ADMIN |
| `/players` | NFL player lookup, search and active-player lists; `POST /players/batch` loads players | Any token; batch is SERVICE only |
| `/teams` | NFL team information and rosters | Any token |
| `/defenses` | NFL team defenses and their weekly and fantasy stats | Any token |
| `/stats` | Weekly, seasonal and top-scorer statistics; batch loads of final and live stats; projections | Any token; batch and projections are SERVICE only |
| `/injuries/batch` | Player injury reports loaded by the pipeline | SERVICE only |
| `/nfl/scoreboard` | Live NFL game scores | Batch is SERVICE only |
| `/ml-service` | Reads for the Python stats/ML service | SERVICE only |
| `/import` | Link a Sleeper or ESPN account and import its leagues | Any user |
| `/fantasy/leagues` | Create, view, update and delete leagues | Members view; commissioner or ADMIN changes |
| `/fantasy/leagues/{id}/invites`, `/fantasy/invites` | Invite existing users to a league; accept or decline | Commissioner invites; invitee responds |
| `/fantasy/leagues/{id}/draft` | Snake or linear draft for native leagues | Commissioner sets up; members pick |
| `/fantasy/leagues/{id}/matchups`, `/standings`, `/season/generate` | Season schedule, weekly matchups and standings | League members or ADMIN |
| `/fantasy/leagues/{id}/trades`, `/fantasy/trades` | Propose, accept, decline, cancel and reverse trades | League members (by role in the trade) |
| `/fantasy/leagues/{id}/history` | League event log | League members or ADMIN |
| `/fantasy/teams` | Fantasy team lookup | League mates |
| `/fantasy/rosters` | Roster lookup and setting a team's lineup | League mates view; owner sets lineup |
| `/fantasy/schedule`, `/fantasy/leagues/weekly/settle` | Imported league schedules and weekly settlement, run by the pipeline | SERVICE only |

Swagger is the authoritative reference for request fields and response shapes. [`docs/api-examples.md`](docs/api-examples.md) has example calls and error tables for the season, lineup, trade and injury routes.

## Project structure

```text
springapi/
├── docs/                         # Additional API examples and notes
├── src/main/java/com/example/StartOrBenchAPI/
│   ├── config/                   # Security, SQL loading, REST client and web configuration
│   ├── security/                 # JWT creation and validation
│   ├── serviceauth/              # SERVICE tokens for the Python stats/ML service
│   ├── users/                    # Accounts, login and Google sign-in
│   ├── nflplayers/               # NFL players
│   ├── nflteams/                 # NFL teams
│   ├── nfldefenses/              # NFL team defenses and D/ST stats
│   ├── nflscores/                # Live NFL scoreboard
│   ├── injuries/                 # Player injury reports
│   ├── stats/                    # Weekly, seasonal and projected statistics
│   ├── mlservice/                # Reads used only by the ML service
│   ├── thirdparty/               # Sleeper and ESPN league import
│   └── fantasy/
│       ├── leagues/              # League create, update, delete
│       ├── invites/              # League invitations
│       ├── draft/                # Drafts for native leagues
│       ├── season/               # Schedule, matchups and standings
│       ├── settlement/           # Weekly scoring and week advance
│       ├── schedule/             # Imported leagues' schedules
│       ├── lock/                 # Per-game lineup and trade lock
│       ├── trades/               # Trades
│       ├── events/               # League event log
│       ├── teamsinfo/            # Fantasy teams and standings
│       ├── rosters/              # Rosters and lineups
│       └── ruleset/              # Roster and scoring rules
├── src/main/resources/
│   ├── db/migration/             # Flyway schema migrations
│   └── sql/                      # SQL loaded by repositories, one statement per file
└── src/test/
    ├── .../                      # Unit tests (controllers, services, repositories with mocked JDBC)
    └── .../it/                   # SQL integration tests against a real PostgreSQL
```

## Database model

The main fantasy data relationships are:

```text
users
  └── fantasy_leagues
        ├── fantasy_team_info
        │     ├── fantasy_rosters
        │     └── fantasy_lineup_weekly
        ├── drafts ── draft_order, draft_picks
        ├── trade_requests ── trade_items
        ├── league_invites, league_events
        └── fantasy_league_schedule ── schedule_matchups
```

- A user can be the commissioner of a native league. Imported (Sleeper/ESPN) leagues have no commissioner.
- A fantasy league contains user-owned fantasy teams. A team's `user_team_id` also identifies its roster.
- Rows in `fantasy_rosters` are players or defenses on a team; `fantasy_lineup_weekly` keeps each week's starters.
- NFL data (`nfl_player_info`, `nfl_player_id_link`, `nfl_team_info`, `nfl_defenses`, the `nfl_*_stats` tables, `nfl_scoreboard` and `nfl_player_injuries`) is shared by every league and loaded by the Python pipeline.

SQL queries are stored outside the Java source under `src/main/resources/sql` and are executed through Spring JDBC. All queries are parameterized.

During pre-alpha development, the team may edit existing Flyway migrations and destroy and rebuild local databases. Once persistent or shared environments exist, applied migrations must be treated as immutable and schema changes must use new migration files.

## Testing

Run the unit tests with:

```bash
./mvnw test
```

The unit tests mock JDBC and never run SQL. SQL and migrations are checked by the integration tests in `src/test/.../it/`, which need a real PostgreSQL. Each test class migrates a throwaway schema and drops it afterwards, but point them at a scratch database anyway:

```bash
SOB_IT_PG_URL=jdbc:postgresql://localhost:5432/<scratch_db> SOB_IT_PG_USER=<user> SOB_IT_PG_PASSWORD=<password> \
  ./mvnw test -Dtest='*IT'
```

Without `SOB_IT_PG_URL` they are reported as skipped. Any change that adds or edits SQL or a migration needs an integration test.

## Current limitations

- The API is not deployed and currently targets local development.
- No free agency or add/drop yet, so trades must leave both rosters at or under the roster size.
- The season ends after the regular season; there are no playoffs.
- A settled week is not recalculated if NFL stats are corrected later.
- Drafts have no pick clock (the commissioner can pick for a stalled team).
- League invites are not emailed; the invitee sees them in the app.
- Injury reports can be loaded but not read yet.

## Contributors

- Jacek Hacking
- Alex
- Arnaud
