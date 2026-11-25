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

# SQL integration tests (opt-in, real Postgres; skipped with a visible reason when SOB_IT_PG_URL is unset)
SOB_IT_PG_URL=jdbc:postgresql://localhost:5432/<scratch_db> SOB_IT_PG_USER=... SOB_IT_PG_PASSWORD=... \
  ./mvnw test -Dtest='*IT'
```

The unit tests mock JDBC and never run a SQL statement. Anything that adds or changes SQL or a migration also needs a
`*IT` test (extend `it/PostgresIT`; it migrates a throwaway schema and drops it afterwards). Use a scratch database.
`*IT` classes are not picked up by plain `./mvnw test`, so `-Dtest='*IT'` is required.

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
`src/main/resources/db/migration/V1__*.sql` … `V32__*.sql` and applies automatically on startup —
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
| `nflplayers` | `GET /players/{id}`, `GET /players?name=`, `GET /players/getAllActive[/…]`, `POST /players/batch` | `searchByName` uses `ILIKE %query%`, capped at 50 results. The batch POST is `hasRole('SERVICE')` only, from the pipeline's weekly `players` job, all-or-nothing and matched on `gsis_id` (unique since V30). It upserts `nfl_player_id_link` first, filling missing ids without overwriting stored ones (`sql/upserts/nfl_player_id_link.sql`), then `nfl_player_info` (`sql/upserts/nfl_player_info.sql`): new players get the full row, existing ones only change team, status and active. Returns info rows actually written, so an unchanged rerun returns 0. `NflPlayerDto` serves reads and this write; its link ids, college and draft fields are write-only, so reads leave them out. Both `NflPlayerDto` and `NflPlayerSummaryDto` carry `injuryStatus` on every read query (`getActivePlayers`, `getActiveByPosition[Paged]`, `findByName`, `findById`, `searchByName`, and the two `nflteams` roster queries below): a `LEFT JOIN` onto the most-recently-updated `nfl_player_injuries` row per player (`DISTINCT ON (player_id) … ORDER BY updated_at DESC`), null when the player has no injury row. On `NflPlayerDto` it's `READ_ONLY` (`nfl_player_info` has no such column — it only ever comes from the join), so a `POST /players/batch` body can't set it |
| `nflteams` | `GET /teams/{teamKey}`, `GET /teams/{teamKey}/roster`, `GET /teams/{teamKey}/{position}` | `teamKey` is uppercased before lookup. Roster reads go through `NflPlayerSummaryDto` (see `nflplayers` above), so they carry `injuryStatus` too |
| `nfldefenses` | `GET /defenses`, `GET /defenses/{teamAbbr}`, `GET /defenses/{teamAbbr}/weekly/{season}/{week}`, `GET /defenses/{teamAbbr}/fantasy/{season}/{week}`, `POST /stats/weekly/defense/live/batch` | Reads need any valid token; the batch POST is `hasRole('SERVICE')` only. A defense is a row in `nfl_defenses` (what `fantasy_rosters.def_id` points at), not a player, so it isn't reachable through `/players` or `NflPosition`. `teamAbbr` is uppercased before lookup. Weekly stats are the raw defensive columns of `nfl_team_weekly_stats` (REG season): sacks, interceptions, fumble recoveries, defensive/ST TDs, safeties, blocks. That weekly route is the nflverse team defense (team pages, 2020 on); points and yards allowed aren't in it. Fantasy D/ST lives separately in `nfl_defense_weekly_stats` (V24), written only by the live job from Sleeper (its poll after a game ends stores the final line, 2026 on): points/yards allowed (Sleeper's, already excluding the opponent's defensive/ST TDs), the raw D/ST stat line for our own scoring engine, and `fantasy_points_ppr`, which is what the app displays. The `/fantasy` route reads it (`NflDefenseFantasyStatsDto`, 404 when there's no row) |
| `stats/season`, `stats/weekly` | `GET /stats/{season}/...`, `GET /stats/weekly/...`, `GET /stats/weekly/{season}/{week}/all`, `GET /stats/weekly/{season}/{week}/highest/{pos}?page=&size=`, `POST /stats/{weekly,season}[/team]/final/batch`, `POST /stats/weekly/live/batch` | Reads need any valid token (user or SERVICE); the batch POSTs are `hasRole('SERVICE')` only, from the pipeline. DTOs mirror their tables column for column (camelCase out, snake_case accepted in via `@JsonAlias`, boxed so `NULL` stays `null`); `StatsSchemaContractTest` checks them, their mappers and SQL against the migrations. Final upserts overwrite the full row (`sql/upserts/nfl_{player,team}_{weekly,seasonal}_stats.sql`); live weekly has its own DTO and SQL that touch only the box-score columns. Upsert params are the camelCase component names (`SimplePropertySqlParameterSource`). The `/all` route returns every player's stats for one season/week in one call (bulk pull for model training). `/highest/{pos}` is the top fantasy scorers at a position, paginated (`NflPosition` enum, size 1–100, default 25). |
| `injuries` | `POST /injuries/batch` | Player injury reports from the Python pipeline, `hasRole('SERVICE')` only (matcher in `SecurityConfig`). Rows are `InjuryDto` `{injury_id, player_id, status, short_news?, long_news?, source?}` (snake_case, camelCase accepted via `@JsonAlias`); `injury_id` (the provider's id), `player_id` (our `nfl_player_id_link` uuid, FK) and `status` are required, empty list = 400. Stored in `nfl_player_injuries` (V32), keyed by `injury_id`. The upsert (`sql/upserts/nfl_player_injuries.sql`) overwrites every column, including `player_id`, but only when something changed (`is distinct from`), so it returns rows actually written and an unchanged rerun returns 0 and keeps `updated_at`. All-or-nothing (`InjuryService` is `@Transactional`); an unknown `player_id` is a 400. No dedicated read route — surfaced instead via `injuryStatus` on `NflPlayerSummaryDto` (see `nflplayers`). `InjuryUpsertIT` covers the SQL |
| `nflscores` | `POST /nfl/scoreboard/batch` | Live game state/scores from the Python live-stats job, `hasRole('SERVICE')` only. The upsert (`sql/nflscores/nfl_scores_concurrent.sql`, one statement — batched per game) never reopens a `post` game or lets an earlier period overwrite a later one; returns rows actually written |
| `stats/projections` | `PUT /stats/projections/batch` | Model predictions + eval, from the Python stats/ML service. `hasRole('SERVICE')` only — see Service auth below |
| `serviceauth` | `POST /service-auth/token` | Public; exchanges an HMAC-signed timestamp for a short-lived SERVICE-role JWT — see Service auth below |
| `mlservice` | `GET /ml-service/stats/weekly/{season}/recent?beforeWeek=&weeks=&position=`, `GET /ml-service/scoreboard/{season}/{week}` | **ML service only.** Reads for the Python stats/ML service, never for the Web app or users: `/ml-service/**` is `hasRole('SERVICE')` for every method in `SecurityConfig` (a USER or ADMIN token gets 403, as does no token), so any future route under that prefix is SERVICE-only by default. Keep Web/user routes out of this package and ML routes out of the Web/user controllers. `recent` returns every finalized REG `nfl_player_weekly_stats` row for weeks `[max(1, beforeWeek - weeks), beforeWeek - 1]` (`weeks` default 5, max 8; `beforeWeek` required, no upper bound), all positions unless `position` is given, as `MlRecentWeeklyStatsDto` (the full weekly row flat in the JSON plus `position` and `fullName` from `nfl_player_info`, both nullable); 204 when empty (e.g. `beforeWeek=1`), 400 for a missing/invalid `beforeWeek`, `weeks` or `position`. Live-only rows (null `season_type`) are excluded until the nightly final job overwrites them. `scoreboard/{season}/{week}` returns that week's stored games in kickoff order (same `NflScoresDto` shape as `/nfl/scoreboard/today`), 204 if none: the live job only stores weeks it has polled, so a future week may be absent. SQL under `sql/mlservice/`; `MlServiceReadsIT` and `SecurityConfigTest` cover it |
| `users` | `POST /login`, `POST /register`, `POST /oauth/google`, `GET /user/{userId}`, `PUT /user/update/{userId}` | Passwords are BCrypt-hashed (`PasswordEncoder`); Google OAuth creates/links an account via `google_subject` |
| `fantasy/leagues` | `GET /fantasy/leagues/{id}`, `POST /fantasy/leagues/create`, `PUT /fantasy/leagues/update/{id}`, `DELETE /fantasy/leagues/{id}` | Update is commissioner-or-ADMIN only (`@fantasyLeagueRepository.isCommissioner`). Delete is `canDeleteLeague`-or-ADMIN: the commissioner of a native league, or — since imported leagues have no commissioner — any user with a team in an imported league. Update is partial (omitted fields unchanged); native `SOB` leagues only, `numTeams` can't drop below the current team count, roster/scoring presets (sent together) lock once `current_week > 0`. Delete relies on `ON DELETE CASCADE` (V19) to remove the league's teams, rosters, schedule and matchups — never the shared `nfl_*` tables. Invites live in `fantasy/invites` (below) |
| `fantasy/invites` | `POST/GET /fantasy/leagues/{id}/invites`, `DELETE /fantasy/leagues/{id}/invites/{inviteId}`, `GET /fantasy/invites`, `POST /fantasy/invites/{inviteId}/accept`, `POST …/decline` | Commissioner-or-ADMIN invites an *existing* account by email (`UserRepository.findRefByEmail`, case-insensitive — `uq_users_email_lower`); no emailing, the invitee sees it in `GET /fantasy/invites`. Native (`SOB`) leagues only. Statuses `PENDING→ACCEPTED/DECLINED/REVOKED`, one pending invite per user per league (partial unique index). A pending invite doesn't reserve a slot: accept re-checks capacity under a league row lock (`lockLeagueSlots`) and creates the team via `TeamInfoRepository.createTeam`. The invitee actions return 404 (not 403) for someone else's invite so ids can't be probed; ownership is checked in `LeagueInviteService`, not `@PreAuthorize` |
| `fantasy/events` | `GET /fantasy/leagues/{id}/history?page=&size=` | Append-only `league_events` log (newest first, size 1–100). Readable by any league member (`isLeagueMember`) or ADMIN; rows flagged `commissioner_only` (invite accepted/declined/revoked) are returned only to the commissioner and ADMINs. Services write events in the **same transaction** as the change (`LeagueEventRepository.record`); payloads hold username/team-name snapshots, never emails. State lives in the owning tables (e.g. `league_invites`) — never read the log to decide what is currently true. `LeagueEventType` is a Java enum stored as text, so new event types need no migration |
| `fantasy/draft` | `POST/DELETE /fantasy/leagues/{id}/draft`, `PUT …/draft/order`, `POST …/draft/order/randomize`, `POST …/draft/start`, `GET …/draft?afterPick=`, `GET …/draft/available?position=&page=&size=`, `POST …/draft/picks` | Native (`SOB`) leagues only — imported leagues keep the provider's id in `fantasy_leagues.draft_id`, so a draft links through `drafts.league_id` instead. Setup (create/delete/order/start) is commissioner-or-ADMIN; members watch, browse and pick. SNAKE or LINEAR, no pick clock (the commissioner may pick for a stalled team). Rounds = the league's `roster_size`, re-read at start. Start requires the league full (`num_teams` teams) and an order covering exactly those teams, then pre-creates every `draft_picks` row (`DraftService.buildPicks`). Every state change row-locks the draft (`lockByLeague`), so picks run one at a time; `uq_draft_player`/`uq_draft_def` make a double pick impossible. A pick adds the player to `fantasy_rosters` with `is_starter = false` — lineups are set by the owner afterwards. Only active QB/RB/WR/TE/K or a team defense are draftable. Once the draft starts, invites/accepts, `numTeams` and roster/scoring presets are locked. Clients poll `GET …/draft?afterPick=<highest pick_no seen>`. Events: `DRAFT_STARTED`, `DRAFT_COMPLETED` only (picks live in `draft_picks`). Start also rejects an odd or `<2` `num_teams` (409: a season is a round robin) and sets the league `status` to `DRAFTING`; the last pick sets `DRAFT_COMPLETE` in the same transaction and publishes `DraftCompletedEvent`, which `SeasonStartListener` handles **after commit** by generating the schedule in its own transaction (see `fantasy/season`) `available` ranks by the *previous* season's regular-season fantasy points (`league.season - 1`), rookies/defenses after, by name; `AvailablePlayerDto` also carries `injuryStatus` (same latest-`nfl_player_injuries`-row join as `nflplayers`), always null for a defense |
| `fantasy/rosters` | `GET /fantasy/rosters/{id}`, `?rosterId=`, `/{userId}/{teamId}`, `?userId=`, `?userId=&leagueId=`, `POST /fantasy/rosters/batch` | See authorization model below. Batch endpoint replaces 3rd-party rosters; `hasRole('SERVICE')` only. **Lineups:** `PUT /fantasy/rosters/{teamId}/lineup` (`FantasyLineupController`/`FantasyLineupService`) takes `{playerIds, defIds}` — the team's full set of starters — and writes `fantasy_rosters.is_starter` — plus, once the league is `IN_SEASON`, the current week's `fantasy_lineup_weekly` rows (`SeasonRepository.snapshotLineup`, same transaction) — (everyone else is benched; empty body benches all; same body twice is a no-op). Team **owner or ADMIN only** (`@teamInfoRepository.isTeamOwner`) — not the commissioner or league mates. Native (`SOB`) leagues only (409 otherwise; the pipeline overwrites imported rosters daily). Starters must be on the roster and fit the league's `RosterConfig` slots (`FantasyLineupService.validateLineup`: K/DEF only their own slots; overflow QB needs a superflex; overflow RB/WR/TE uses flex, then leftover superflex; fewer starters than slots is fine). Roster rows are row-locked while the lineup is validated and saved. **Per-game lock (`fantasy/lock`)** once the league is `IN_SEASON`: a player or defense is locked when its NFL team's game for the league's `current_week` has started (`nfl_scoreboard` `game_state <> 'pre'` or `game_datetime <= now`; `LockRules`). A change is the difference between the submitted starters and the persisted `fantasy_lineup_weekly` starters, so leaving a locked starter out counts as benching him; any locked player in the difference is a 409 and nothing is written. No scoreboard row for a team is fine only on its bye (`nfl_team_info.bye_week`); otherwise it **fails closed** (locked, logged) once any game of the week has begun. Time is the database `now()` (`LineupLockService.now()`, injectable in tests) and the check runs under the league row lock (`SeasonRepository.lockLeague`, the same lock settlement takes), so a write can't land in a week settlement is closing. Lock order everywhere: league row, then trade row, then roster rows. Before the season (any status but `IN_SEASON`) there is no lock |
| `fantasy/teamsinfo` | `GET /fantasy/teams/{userTeamId}`, `?userId=`, `POST /fantasy/teams/standings/batch` | Batch endpoint upserts 3rd-party weekly standings, all-or-nothing via `@Transactional`; `hasRole('SERVICE')` only |
| `thirdparty` | `POST /import` | Links the caller's Sleeper or ESPN account and imports its leagues — see Third-party provider clients below |
| `fantasy/season` | `GET /fantasy/leagues/{id}/matchups?week=`, `GET …/standings`, `POST …/season/generate` | Native (`SOB`) leagues only, except `matchups`, which also serves imported leagues (their games come from `fantasy/schedule`). Each game's `homeProjected`/`awayProjected` is summed on read (`findMatchups.sql`) from that side's current starters (`fantasy_rosters.is_starter`) and our `nfl_player_projected_stats` for the week, only while the game is unsettled (`settled_at` null, so the current and future weeks), for any league; null when no starter has a projection. Nothing stores or schedules it. `fantasy_leagues.status` (V25; NULL for imported) is `PRE_DRAFT→DRAFTING→DRAFT_COMPLETE→IN_SEASON→REGULAR_SEASON_COMPLETE`; `num_weeks`/`start_week` are the season length and the first NFL week used, `current_week` is the **first unsettled week**. `ScheduleService.generate` (own `REQUIRES_NEW` transaction, league row lock, idempotent) builds the circle-method round robin (`ScheduleBuilder`: even team count, `min(num_weeks, 18 - start_week + 1)` weeks, default 14), the first-week lineups (`LineupDefaults` picks starters only for a team with none set), then `activate`s the league. `start_week` is the first `nfl_scoreboard` week of the season in which no game has started (week 1 if the season isn't loaded). If generation fails after the final pick, the pick stays, the league stays `DRAFT_COMPLETE`, a commissioner-only `SCHEDULE_GENERATION_FAILED` event is written, and the commissioner or an ADMIN retries with `POST …/season/generate`. Reads are member-or-ADMIN (`hasRole('ADMIN') or (hasRole('USER') and isLeagueMember)`: the role check comes first so a SERVICE principal, `stats-service`, is never parsed as a UUID); 403 → 404 (no league; standings of an imported league) → 400 (week out of range). **`fantasy_lineup_weekly`** (team, season, week, asset, `is_starter`) is the per-week lineup; `fantasy_rosters.is_starter` stays as the mirror of the current week so every existing roster read is unchanged. Standings order is `(wins + 0.5 * ties) DESC, tot_points DESC, user_team_id ASC` (`tot_points` is points for). Scoring and settlement (`current_week` advance) come in later changes |
| `fantasy/schedule` | `POST /fantasy/schedule/batch`, `PUT /fantasy/schedule/matchups/batch` | Imported (Sleeper/ESPN) leagues' schedules, written by the pipeline (`fantasy_matchups.py`) and, for pairings, by `POST /import`; **SERVICE only** (matchers in `SecurityConfig`). Native leagues are refused (pairings: 400) or skipped (updates: not counted). Pairings rows are `{leagueId, season, week, home, away?}`: every league week named is made to hold exactly those games (week created if missing, stale games deleted **before** inserts so V25's one-game-per-week trigger never fires, unchanged games keep their points); weeks not named are untouched; returns games inserted. Updates are `{matchupId, homePoints?, awayPoints?, result?}` with `coalesce` semantics (`sql/fantasy/schedule/updateMatchup.sql`), so the live-score job and the daily finals never clear each other; a decided result (H/A/T) stamps `settled_at` once; returns games updated. Both all-or-nothing |
| `fantasy/settlement` | `POST /fantasy/leagues/weekly/settle` | **SERVICE only** (matcher in `SecurityConfig`; ADMIN/USER get 403; the handler never reads the principal). Body `{season, week 1..18}`, unknown fields rejected (`@JsonAnySetter` throws, because Boot's Jackson ignores unknowns). Response `{settled:[{leagueId, week, newCurrentWeek, leagueStatus}], skipped:[{leagueId, reason}]}`; reasons `GAMES_NOT_FINAL`/`STATS_NOT_FINAL` are expected (retry later), `ERROR` is not. `WeeklySettlementService` (deliberately not `@Transactional`; a `TransactionTemplate` per league) takes the league row lock, re-checks `IN_SEASON` and `current_week == week`, gates on the week (every `nfl_scoreboard` game `post` and not postponed/canceled/suspended/delayed, at least one game loaded) and on the starters (`StarterRow.statsFinal`: bye = fine; defense needs a row; a player needs the final nflverse row, i.e. `fantasy_points IS NOT NULL`, or no row at all once final stats for their NFL team exist = did not play), then scores with `ScoringEngine`, settles the matchups, recomputes W/L/T and PF/PA from all settled matchups, copies the lineup forward (`ON CONFLICT DO NOTHING`) and advances `current_week` / `status`. `ScoringEngine`: players `fantasy_points_ppr - (1 - pointsPerReception) * receptions`; **kickers are computed** (nflverse stores 0): FG under 40 = 3, 40-49 = 4, 50+ = 5, PAT = 1, missed FG = -1; defenses use `nfl_defense_weekly_stats.fantasy_points_ppr`. Known limit: defense lines have no write timestamp, so a still-live defense line can't be told from a final one beyond the all-games-final gate; a settled week is not recomputed if stats are corrected later (no admin re-settle yet) |
| `fantasy/trades` | `POST/GET /fantasy/leagues/{id}/trades`, `GET /fantasy/trades/{tradeId}`, `POST …/trades/{tradeId}/accept\|decline\|cancel\|reverse` | Native (`SOB`) leagues only. Propose is from the **caller's own team** in the league to `recipientTeamId` (`give`/`receive` = `{playerIds, defIds}`; one side may be empty; assets must be on the right rosters). **Accept executes immediately**: `fantasy_rosters.roster_id` is moved between the teams and moved players land on the bench (`is_starter = false`). Who may act is decided in `TradeService` (it depends on the trade): only the recipient's owner accepts/declines, only the proposer's owner cancels, only the commissioner/ADMIN reverses (even ADMINs can't accept for someone else); outsiders get 404. Accept re-locks both rosters (`lockRosterEntries`, id order) and re-checks every asset is still with its giver and neither team ends over `roster_size` (no add/drop exists, so sides must balance). `reverse` moves everything back, but only if it's all still where the trade put it — otherwise 409 naming the later trade to undo first (`findLaterTrade`; orders by `responded_at`, set with `clock_timestamp()` not `now()` so it follows real roster-change order). Closed while the league's draft is in progress. **Lock:** propose, accept and reverse reject (409) a trade containing a locked asset (same `LineupLockService` rule as lineups; declining and cancelling stay allowed). After an accept or reverse in season, both teams' current-week `fantasy_lineup_weekly` rows are rebuilt from their rosters in the same transaction (traded-away starters leave, arrivals are bench). **Expiry (`TradeExpiryService`, V26 adds `EXPIRED`):** lazily, when a PENDING trade is read, listed or about to be acted on, it becomes `EXPIRED` if it is older than `trades.pending-ttl-hours` (default 48, must be positive) or any asset is locked, with a null-actor `TRADE_EXPIRED` event (`system: true`, reason `TIME_LIMIT` or `ASSET_LOCKED`). Expiry runs in its own `REQUIRES_NEW` transaction so it survives the rejected request, which means it must run **before** the caller takes the league or trade row lock (it would wait on them); `TradeService.loadForAction` does that. Events `TRADE_PROPOSED/ACCEPTED/DECLINED/CANCELLED/REVERSED/EXPIRED` (public; payload = team names + player-name snapshots). A pending trade whose asset moves elsewhere still fails at accept time |
| `fantasy/ruleset` | *(no controller)* | `RulesetV1`/`RulesetPresets`/`ScoringEngine` — shared scoring/roster config used by `LeagueService` |

### Which routes are open

Only the ways to *get* a token skip authentication: `POST /login`, `POST /register`, `POST /oauth/google`, and
`POST /service-auth/token` (`permitAll()` in `SecurityConfig`), plus the Swagger docs (`/v3/api-docs`,
`/swagger-ui`), left open for dev. **Everything else — including all `GET` NFL/stats/defense data — needs a valid bearer token** via
`anyRequest().authenticated()`; a `SERVICE` token also counts, so the Python service can read stats with the token it
already gets. `SecurityConfigTest` locks this down (no token → 403 across the data and fantasy routes; sign-in routes and docs stay open).
The `/ml-service/**` routes are the exception: they need a `SERVICE` token (user and admin tokens are rejected), but only under the `production` profile — `LocalSecurityConfig` (`SPRING_PROFILES_ACTIVE=local`) still permits everything — it's a manual dev opt-out.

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

`POST /import` (`ThirdPartyImportController` → `ThirdPartyImportService`) links the logged-in user's
provider account and imports its leagues:
- Sleeper: `{"provider":"sleeper","sleeperUsername":"..."}` — one username covers every league that
  season.
- ESPN: `{"provider":"espn","espnLeagueId":123,"swid":"...","espnS2":"..."}` — one league per import;
  ESPN has no "list my leagues" call. ESPN only checks `espn_s2` for access; the SWID identifies which
  team is the user's.
- Blank account fields fall back to the user's saved profile (`users.sleeper_username`, `espn_swid`,
  `espn_s2`, via `UserRepository.findProviderAccount` — kept off `UserDto` so the cookie is never
  serialized). The ESPN league id never does. The season comes from `thirdparty.season`.
- Order matters: fetch first, then save the account to the profile (so a bad username/cookie is
  never saved; the unique constraints turn "already linked by another user" into a 409), then write
  each league in its own transaction (`ThirdPartyImportRepository.importLeague`) so one bad league
  doesn't roll back the rest. The service itself is deliberately not `@Transactional` — no DB
  connection is held during provider HTTP.
- Whoever imports the account claims its team (`upsertTeam` sets `user_id` for the team owned by the
  importing account and keeps other teams' existing links).
- After each league is written, its regular-season pairings are stored too (`FantasyProviderClient.fetchSchedule`
  → `ImportedScheduleService.replacePairings`), so matchups show right away. Sleeper: weeks `start_week` up to
  `playoff_week_start - 1`, one matchups call each, lower `roster_id` home; ESPN: one `mMatchupScore` request, its own
  home/away. Games the provider has already closed (Sleeper weeks up to `last_scored_leg`, ESPN `winner` set) also get
  their points and result (`ImportedScheduleService.recordFinals`), so a league's history shows on import. These
  mirror the pipeline's `fantasy_matchups.py` so its next run changes nothing. Best effort: a schedule failure is
  logged and the league still counts as imported; the pipeline fills it in later.

Outbound calls use `RestClient` with the shared `config/RestClientConfig` builder (explicit
timeouts). Each provider implements `FantasyProviderClient` and is picked up by
`FantasyProviderClientFactory`; `providerName()` must match `fantasy_leagues.provider`, which is
**lowercase** (`"sleeper"`, `"espn"`) because the Python pipeline writes and filters on lowercase.
Clients translate provider JSON into the neutral `thirdparty/dto/Imported*Dto` records, and report
failures as `ResponseStatusException` (404 unknown user/league, 400 bad ESPN cookies, 502 provider
down) with a user-safe reason, which the controller returns as `{"error": ...}`.

Import SQL lives in `sql/thirdparty/` (one statement per file, named params); player ids map to ours
through `nfl_player_id_link` (`sleeper_id` / `espn_id`) and defenses through `nfl_defenses` by team
abbreviation. The daily roster and weekly standings refreshes stay in the Python pipeline
(`database_local/pipeline/thirdpartyfantasy.py`), which posts to the `SERVICE`-only batch endpoints;
the standings batch also carries each league's `current_week` from the provider. Keep
`fantasy_standings_weekly.sql` to one statement — it's batched per team.
