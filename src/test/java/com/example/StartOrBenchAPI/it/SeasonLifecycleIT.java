package com.example.StartOrBenchAPI.it;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.draft.DraftRepository;
import com.example.StartOrBenchAPI.fantasy.draft.DraftService;
import com.example.StartOrBenchAPI.fantasy.draft.DraftType;
import com.example.StartOrBenchAPI.fantasy.draft.dto.CreateDraftDto;
import com.example.StartOrBenchAPI.fantasy.draft.dto.MakePickDto;
import com.example.StartOrBenchAPI.fantasy.events.LeagueEventRepository;
import com.example.StartOrBenchAPI.fantasy.leagues.FantasyLeagueRepository;
import com.example.StartOrBenchAPI.fantasy.rosters.FantasyLineupService;
import com.example.StartOrBenchAPI.fantasy.rosters.FantasyRosterRepository;
import com.example.StartOrBenchAPI.fantasy.rosters.dto.RosterPlayerDto;
import com.example.StartOrBenchAPI.fantasy.rosters.dto.SetLineupDto;
import com.example.StartOrBenchAPI.fantasy.ruleset.RulesetPresets;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.RosterPreset;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.ScoringPreset;
import com.example.StartOrBenchAPI.fantasy.season.ScheduleService;
import com.example.StartOrBenchAPI.fantasy.season.SeasonRepository;
import com.example.StartOrBenchAPI.fantasy.season.SeasonService;
import com.example.StartOrBenchAPI.fantasy.season.SeasonStartListener;
import com.example.StartOrBenchAPI.fantasy.season.dto.MatchupsDto;
import com.example.StartOrBenchAPI.fantasy.season.dto.StandingDto;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.TeamInfoRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.web.server.ResponseStatusException;

import javax.sql.DataSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The season lifecycle on a real Postgres with the real repositories, services, transactions and the after-commit
 * hook: draft completion starts the season, a failed start is recoverable, lineups stay in step, odd leagues are
 * refused. Each test builds its own leagues, so tests don't depend on order.
 */
class SeasonLifecycleIT extends PostgresIT {

    @Configuration
    @EnableTransactionManagement
    @Import({SqlLoader.class, FantasyLeagueRepository.class, TeamInfoRepository.class, DraftRepository.class,
            FantasyRosterRepository.class, LeagueEventRepository.class, SeasonRepository.class, DraftService.class,
            ScheduleService.class, SeasonService.class, FantasyLineupService.class, SeasonStartListener.class,
            com.example.StartOrBenchAPI.fantasy.lock.LineupLockRepository.class,
            com.example.StartOrBenchAPI.fantasy.lock.LineupLockService.class})
    static class Config {
        @Bean DataSource appDataSource() {
            // a fresh connection per transaction (REQUIRES_NEW needs two), all pointed at the test schema
            Properties p = new Properties();
            p.setProperty("currentSchema", schema);
            DriverManagerDataSource ds = new DriverManagerDataSource(System.getenv("SOB_IT_PG_URL"),
                    System.getenv().getOrDefault("SOB_IT_PG_USER", "postgres"),
                    System.getenv().getOrDefault("SOB_IT_PG_PASSWORD", ""));
            ds.setConnectionProperties(p);
            return ds;
        }
        @Bean JdbcTemplate appJdbc(DataSource ds) { return new JdbcTemplate(ds); }
        @Bean NamedParameterJdbcTemplate appNamedJdbc(DataSource ds) { return new NamedParameterJdbcTemplate(ds); }
        @Bean PlatformTransactionManager txManager(DataSource ds) { return new DataSourceTransactionManager(ds); }
        @Bean ObjectMapper objectMapper() { return new ObjectMapper(); }
    }

    private static AnnotationConfigApplicationContext ctx;
    private static DraftService draftService;
    private static ScheduleService scheduleService;
    private static SeasonService seasonService;
    private static SeasonRepository seasonRepo;
    private static FantasyLineupService lineupService;
    private static FantasyLeagueRepository leagueRepo;
    private static FantasyRosterRepository rosterRepo;

    private static UUID user;
    private static int externalId = -1000;

    @BeforeAll
    static void start() {
        openSchema();
        migrate("latest");
        ctx = new AnnotationConfigApplicationContext(Config.class);
        draftService = ctx.getBean(DraftService.class);
        scheduleService = ctx.getBean(ScheduleService.class);
        seasonService = ctx.getBean(SeasonService.class);
        seasonRepo = ctx.getBean(SeasonRepository.class);
        lineupService = ctx.getBean(FantasyLineupService.class);
        leagueRepo = ctx.getBean(FantasyLeagueRepository.class);
        rosterRepo = ctx.getBean(FantasyRosterRepository.class);
        user = jdbc.queryForObject("""
                insert into users (email, first_name, last_name, username) values ('a@b.c', 'A', 'B', 'it_user')
                returning user_id""", UUID.class);
    }

    @AfterAll
    static void stop() {
        ctx.close();
        dropSchema();
    }

    // ---- fixtures ----

    /** A native league created through the real SQL, with the standard roster rules. */
    private long newLeague(int numTeams, int rosterSize) {
        return jdbc.queryForObject("""
                insert into fantasy_leagues (external_id, provider, season, league_name, visibility, join_policy,
                                             roster_size, num_teams, league_rules, status)
                values (?, 'SOB', 2026, 'it', 'PRIVATE', 'OPEN', ?, ?, ?::jsonb, 'PRE_DRAFT') returning league_id""",
                Long.class, externalId--, rosterSize, numTeams, rulesJson());
    }

    private static String rulesJson() {
        try {
            return new ObjectMapper().writeValueAsString(RulesetPresets.build(RosterPreset.STANDARD, ScoringPreset.FULL_PPR));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private List<UUID> newTeams(long leagueId, int n) {
        List<UUID> teams = new ArrayList<>();
        for (int i = 1; i <= n; i++) {
            teams.add(jdbc.queryForObject("""
                    insert into fantasy_team_info (league_id, provider_team_id, tot_points, wins, losses, team_name, owner_name)
                    values (?, ?, 0, 0, 0, ?, 'o') returning user_team_id""", UUID.class, leagueId, i, "Team " + i));
        }
        return teams;
    }

    private UUID newPlayer(String position) {
        UUID id = jdbc.queryForObject("insert into nfl_player_id_link default values returning player_id", UUID.class);
        jdbc.update("insert into nfl_player_info (player_id, position, active, full_name) values (?, ?, true, ?)",
                id, position, position + " " + id.toString().substring(0, 4));
        return id;
    }

    /** Runs a whole draft with admin picks: every team ends with rosterSize players, 1 QB / 1 RB / rest WR. */
    private void draftEverything(long leagueId, List<UUID> teams, int rosterSize) {
        draftService.createDraft(leagueId, new CreateDraftDto(DraftType.LINEAR, null));
        draftService.setOrder(leagueId, teams);
        draftService.startDraft(leagueId, user);
        int picks = teams.size() * rosterSize;
        for (int i = 0; i < picks; i++) {
            String position = i < teams.size() ? "QB" : i < 2 * teams.size() ? "RB" : "WR";
            draftService.makePick(leagueId, user, true, new MakePickDto(newPlayer(position), null));
        }
    }

    private String status(long leagueId) {
        return jdbc.queryForObject("select status from fantasy_leagues where league_id = ?", String.class, leagueId);
    }

    private int count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Integer.class, args);
    }

    // ---- tests ----

    @Test
    void draftingAFourTeamLeagueStartsTheSeasonOnItsOwn() {
        long league = newLeague(4, 3);
        List<UUID> teams = newTeams(league, 4);
        assertThat(status(league)).isEqualTo("PRE_DRAFT");

        draftService.createDraft(league, new CreateDraftDto(DraftType.SNAKE, null));
        draftService.setOrder(league, teams);
        draftService.startDraft(league, user);
        assertThat(status(league)).isEqualTo("DRAFTING");
        for (int i = 0; i < 12; i++) {
            draftService.makePick(league, user, true, new MakePickDto(newPlayer(i < 4 ? "QB" : i < 8 ? "RB" : "WR"), null));
        }

        // the draft is done and the after-commit hook started the season
        assertThat(count("select count(*) from drafts where league_id = ? and status = 'COMPLETED'", league)).isEqualTo(1);
        assertThat(status(league)).isEqualTo("IN_SEASON");
        Map<String, Object> row = jdbc.queryForMap(
                "select num_weeks, start_week, current_week from fantasy_leagues where league_id = ?", league);
        assertThat(row.get("start_week")).isEqualTo(1);
        assertThat(row.get("current_week")).isEqualTo(1);
        assertThat(row.get("num_weeks")).isEqualTo(14);

        assertThat(count("select count(*) from fantasy_league_schedule where league_id = ?", league)).isEqualTo(14);
        assertThat(count("""
                select count(*) from schedule_matchups m join fantasy_league_schedule s on s.schedule_id = m.schedule_id
                where s.league_id = ? and m.result = 'P' and m.home_points is null""", league)).isEqualTo(28);
        // every team's whole roster is in the week-1 lineup, with the same starter flags as the roster
        for (UUID team : teams) {
            assertThat(lineupRows(team, 1)).isEqualTo(rosterRows(team));
            assertThat(rosterRows(team)).hasSize(3);
            assertThat(rosterRows(team).stream().filter(r -> r.endsWith(":true")).count()).isEqualTo(3);
        }
        assertThat(count("select count(*) from league_events where league_id = ? and event_type = 'SCHEDULE_GENERATED'", league))
                .isEqualTo(1);

        MatchupsDto week1 = seasonService.matchups(league, null);
        assertThat(week1.week()).isEqualTo(1);
        assertThat(week1.matchups()).hasSize(2);
        assertThat(week1.matchups().get(0).homeTeamName()).startsWith("Team");
        assertThat(week1.matchups().get(0).result()).isEqualTo("P");
        assertThat(seasonService.matchups(league, 14).matchups()).hasSize(2);
        assertThatThrownBy(() -> seasonService.matchups(league, 15)).isInstanceOf(ResponseStatusException.class);

        List<StandingDto> standings = seasonService.standings(league);
        assertThat(standings).hasSize(4);
        assertThat(standings).allSatisfy(s -> assertThat(s.wins() + s.losses() + s.ties()).isZero());
        assertThat(standings.stream().map(StandingDto::rank).toList()).containsExactly(1, 2, 3, 4);
        // all-equal records break ties by team id, ascending (Postgres orders uuids bytewise, which is the hex string order)
        assertThat(standings.stream().map(s -> s.teamId().toString()).toList()).isSorted();
    }

    @Test
    void generatingTwiceChangesNothing() {
        long league = newLeague(2, 2);
        draftEverything(league, newTeams(league, 2), 2);
        assertThat(status(league)).isEqualTo("IN_SEASON");
        int schedule = count("select count(*) from fantasy_league_schedule where league_id = ?", league);
        int lineup = count("select count(*) from fantasy_lineup_weekly");

        scheduleService.generate(league, user);

        assertThat(count("select count(*) from fantasy_league_schedule where league_id = ?", league)).isEqualTo(schedule);
        assertThat(count("select count(*) from fantasy_lineup_weekly")).isEqualTo(lineup);
    }

    @Test
    void aFailedStartKeepsTheLastPickAndCanBeRetried() {
        long league = newLeague(4, 3);
        List<UUID> teams = newTeams(league, 4);
        // roster rules missing: generation fails after it has already written schedule rows in its transaction
        jdbc.update("update fantasy_leagues set league_rules = '{}'::jsonb where league_id = ?", league);

        draftEverything(league, teams, 3);

        assertThat(count("select count(*) from drafts where league_id = ? and status = 'COMPLETED'", league)).isEqualTo(1);
        assertThat(count("select count(*) from draft_picks where draft_id = (select draft_id from drafts where league_id = ?) and player_id is not null", league))
                .isEqualTo(12);
        assertThat(count("select count(*) from fantasy_rosters r join fantasy_team_info t on t.user_team_id = r.roster_id where t.league_id = ?", league))
                .isEqualTo(12);
        assertThat(status(league)).isEqualTo("DRAFT_COMPLETE");
        assertThat(count("select count(*) from fantasy_league_schedule where league_id = ?", league)).isZero();
        assertThat(count("""
                select count(*) from schedule_matchups m join fantasy_league_schedule s on s.schedule_id = m.schedule_id
                where s.league_id = ?""", league)).isZero();
        assertThat(count("select count(*) from fantasy_lineup_weekly w join fantasy_team_info t on t.user_team_id = w.team_id where t.league_id = ?", league))
                .isZero();
        assertThat(count("select count(*) from league_events where league_id = ? and event_type = 'SCHEDULE_GENERATION_FAILED' and commissioner_only", league))
                .isEqualTo(1);

        // fix the cause, then retry the way the endpoint does
        jdbc.update("update fantasy_leagues set league_rules = ?::jsonb where league_id = ?", rulesJson(), league);
        scheduleService.generate(league, user);

        assertThat(status(league)).isEqualTo("IN_SEASON");
        assertThat(count("select count(*) from fantasy_league_schedule where league_id = ?", league)).isEqualTo(14);
    }

    @Test
    void aLineupChangeInSeasonUpdatesTheWeeklyLineupInTheSameTransaction() {
        long league = newLeague(2, 4);
        List<UUID> teams = newTeams(league, 2);
        draftEverything(league, teams, 4);
        assertThat(status(league)).isEqualTo("IN_SEASON");
        UUID team = teams.get(0);

        List<RosterPlayerDto> roster = rosterRepo.findDetailedByTeamId(team);
        RosterPlayerDto qb = roster.stream().filter(r -> "QB".equals(r.position())).findFirst().orElseThrow();
        lineupService.setLineup(team, new SetLineupDto(List.of(qb.playerId()), List.of()));

        assertThat(rosterRows(team).stream().filter(r -> r.endsWith(":true")).count()).isEqualTo(1);
        assertThat(lineupRows(team, 1)).isEqualTo(rosterRows(team));
        // other weeks and other teams are untouched
        assertThat(count("select count(*) from fantasy_lineup_weekly where team_id = ? and week <> 1", team)).isZero();
        assertThat(lineupRows(teams.get(1), 1)).isEqualTo(rosterRows(teams.get(1)));

        lineupService.setLineup(team, new SetLineupDto(List.of(), List.of()));
        assertThat(lineupRows(team, 1).stream().noneMatch(r -> r.endsWith(":true"))).isTrue();
        assertThat(lineupRows(team, 1)).isEqualTo(rosterRows(team));
    }

    @Test
    void anOddLeagueIsRefusedAtStartWithNothingChanged() {
        long league = newLeague(3, 2);
        List<UUID> teams = newTeams(league, 3);
        draftService.createDraft(league, new CreateDraftDto(DraftType.LINEAR, null));
        draftService.setOrder(league, teams);

        assertThatThrownBy(() -> draftService.startDraft(league, user))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode().value()).isEqualTo(409));

        assertThat(count("select count(*) from draft_picks where draft_id = (select draft_id from drafts where league_id = ?)", league)).isZero();
        assertThat(count("select count(*) from drafts where league_id = ? and status = 'NOT_STARTED'", league)).isEqualTo(1);
        assertThat(status(league)).isEqualTo("PRE_DRAFT");
        assertThat(count("select count(*) from league_events where league_id = ? and event_type = 'DRAFT_STARTED'", league)).isZero();
    }

    @Test
    void theSeasonStartsAtTheFirstNflWeekNoGameHasStarted() {
        int season = 2031;
        game(season, 1, "post", -72);
        game(season, 1, "post", -72);
        game(season, 2, "post", -48);
        game(season, 2, "in", -48);      // week 2 has begun
        game(season, 3, "pre", 48);
        game(season, 3, "pre", 48);
        game(season, 4, "pre", 96);

        assertThat(seasonRepo.scoreboardRowCount(season)).isEqualTo(7);
        assertThat(seasonRepo.firstUnstartedWeek(season)).contains(3);
        assertThat(seasonRepo.scoreboardRowCount(2032)).isZero();
        assertThat(seasonRepo.firstUnstartedWeek(2032)).isEmpty();
    }

    @Test
    void aPreStateGameWhoseKickoffHasAlreadyPassedCountsAsStarted() {
        // A backfilled schedule whose game_state is never flipped from 'pre' for past weeks (nothing polls them
        // live anymore) must still count as started once its real kickoff has passed - otherwise schedule
        // generation picks a week that the lineup/trade lock (fantasy/lock/teamStates.sql) considers already begun.
        int season = 2033;
        game(season, 1, "pre", -72);
        game(season, 2, "pre", 48);

        assertThat(seasonRepo.firstUnstartedWeek(season)).contains(2);
        jdbc.update("delete from nfl_scoreboard where season = ?", season);
    }

    @Test
    void deletingALeagueTakesItsScheduleAndLineupsWithIt() {
        long league = newLeague(2, 2);
        List<UUID> teams = newTeams(league, 2);
        draftEverything(league, teams, 2);
        assertThat(count("select count(*) from fantasy_league_schedule where league_id = ?", league)).isPositive();

        assertThat(leagueRepo.deleteLeague(league)).isTrue();

        assertThat(count("select count(*) from fantasy_league_schedule where league_id = ?", league)).isZero();
        assertThat(count("select count(*) from fantasy_lineup_weekly where team_id = ?", teams.get(0))).isZero();
    }

    private int gameId = 1;

    @BeforeEach
    void resetGameId() {
        gameId = (int) (System.nanoTime() % 1_000_000);
    }

    @AfterEach
    void cleanUpGames() {
        jdbc.update("delete from nfl_scoreboard where season in (2031, 2032)");
    }

    /** @param hoursFromNow kickoff relative to now; negative for a game already underway/finished. */
    private void game(int season, int week, String state, int hoursFromNow) {
        jdbc.update("""
                insert into nfl_scoreboard (gameid, season, week, game_datetime, game_state, game_status, period, gameclock,
                                            home_team, home_score, away_team, away_score)
                values (?, ?, ?, now() + make_interval(hours => ?), ?, 'STATUS_X', 1, '0:00', 'KC', 0, 'DEN', 0)""",
                gameId++, season, week, hoursFromNow, state);
    }

    /** "<asset id>:<is_starter>" for each of the team's roster entries, sorted. */
    private List<String> rosterRows(UUID team) {
        return jdbc.queryForList("""
                select coalesce(player_id, def_id)::text || ':' || is_starter as r
                from fantasy_rosters where roster_id = ? order by 1""", String.class, team);
    }

    private List<String> lineupRows(UUID team, int week) {
        return jdbc.queryForList("""
                select coalesce(player_id, def_id)::text || ':' || is_starter as r
                from fantasy_lineup_weekly where team_id = ? and season = 2026 and week = ? order by 1""",
                String.class, team, week);
    }
}
