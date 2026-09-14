# StartOrBenchAPI

StartOrBenchAPI is the Spring Boot backend for Start or Bench, a fantasy football application developed as a senior capstone project. The API handles user authentication, NFL player and team data, statistics, and fantasy league management.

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
./mvnw spring-boot:run
```

If your PostgreSQL connection differs from the defaults, set the relevant `PG*` environment variables before starting the application.

### IntelliJ IDEA

1. Open the `springapi` directory as a Maven project.
2. Open **Run > Edit Configurations**.
3. Select the `StartOrBenchApiApplication` run configuration.
4. Add `JWTSECRET`, `GOOGLE_CLIENT_ID`, and any required `PG*` variables under **Environment variables**.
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

Log in using a username or email and password:

```http
POST /login
```

A successful login returns an application JWT. Send it with every protected request:

```http
Authorization: Bearer <JWT>
```

The security filter validates the JWT and exposes its subject as the authenticated user's ID. Controllers use this identity for operations such as assigning the commissioner when a fantasy league is created.

Public read endpoints include NFL players, NFL teams, and statistics. Fantasy league, fantasy team, fantasy roster, and user-management operations require authentication unless the active security profile says otherwise.

## Endpoint groups

| Route group | Purpose | Status |
|---|---|---|
| `/register`, `/login` | Account creation and JWT authentication | Implemented |
| `/players` | NFL player lookup, search, and active-player lists | Implemented |
| `/teams` | NFL team information and roster summaries | Implemented |
| `/stats` | Weekly and seasonal player statistics | Implemented |
| `/fantasy/leagues` | Fantasy league lookup and creation | Creation under active development |
| `/fantasy/teams` | Fantasy team lookup | Read operations implemented |
| `/fantasy/rosters` | Fantasy roster lookup | Read operations implemented |
| `/trades` | Fantasy trade management | Planned/incomplete |
| `/user` | User profile management | Planned/incomplete |

Some mapped controller routes are placeholders and should not yet be treated as functional. Use Swagger and the controller implementation to confirm the current status of an endpoint.

## Project structure

```text
springapi/
├── docs/                         # Additional API examples and notes
├── src/main/java/com/example/StartOrBenchAPI/
│   ├── config/                   # Application, SQL, web, and security configuration
│   ├── security/                 # JWT handling and authenticated-user support
│   ├── users/                    # User authentication and persistence
│   ├── nflplayers/               # NFL player endpoints and queries
│   ├── nflteams/                 # NFL team endpoints and queries
│   ├── stats/                    # Weekly and seasonal statistics
│   └── fantasy/
│       ├── leagues/              # Fantasy league operations
│       ├── teamsinfo/            # User-owned fantasy teams
│       ├── rosters/              # Fantasy roster entries
│       ├── ruleset/              # Roster and scoring rules
│       └── trades/               # Trade operations under development
├── src/main/resources/
│   ├── db/migration/             # Flyway schema migrations
│   └── sql/                      # SQL queries loaded by repositories
└── src/test/                     # Controller and repository tests
```

## Database model

The main fantasy data relationships are:

```text
users
  └── fantasy_leagues
        └── fantasy_team_info
              └── fantasy_rosters
```

- A user can act as the commissioner of a fantasy league.
- A fantasy league contains user-owned fantasy teams.
- A fantasy team's `user_team_id` also identifies its roster.
- Rows in `fantasy_rosters` represent players or defenses assigned to that team.
- NFL information and statistics are stored separately and referenced by fantasy roster entries.

SQL queries are stored outside the Java source under `src/main/resources/sql` and are executed through Spring JDBC.

During pre-alpha development, the team may edit existing Flyway migrations and destroy and rebuild local databases. Once persistent or shared environments exist, applied migrations must be treated as immutable and schema changes must use new migration files.

## Testing

Run the automated test suite with:

```bash
./mvnw test
```

The API and DTOs are evolving quickly, so tests must be updated whenever endpoint contracts or database mappings change.

## Current limitations

- The API is not deployed and currently targets local development.
- Fantasy league creation is under active development.
- League update, invitation, and deletion operations are incomplete.
- Commissioner fantasy-team creation is not yet part of the league-creation transaction.
- Trade operations are incomplete.
- Some user profile operations are incomplete.
- Existing tests require continued synchronization with evolving DTOs and schemas.

## Contributors

- Jacek Hacking
- Alex
- Arnaud
