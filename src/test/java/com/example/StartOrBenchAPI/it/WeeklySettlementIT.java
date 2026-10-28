package com.example.StartOrBenchAPI.it;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.events.LeagueEventRepository;
import com.example.StartOrBenchAPI.fantasy.ruleset.RulesetPresets;
import com.example.StartOrBenchAPI.fantasy.ruleset.ScoringEngine;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.RosterPreset;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.ScoringPreset;
import com.example.StartOrBenchAPI.fantasy.season.SeasonRepository;
import com.example.StartOrBenchAPI.fantasy.season.SeasonService;
import com.example.StartOrBenchAPI.fantasy.season.dto.MatchupDto;
import com.example.StartOrBenchAPI.fantasy.season.dto.StandingDto;
import com.example.StartOrBenchAPI.fantasy.settlement.SettlementRepository;
import com.example.StartOrBenchAPI.fantasy.settlement.WeeklySettlementService;
import com.example.StartOrBenchAPI.fantasy.settlement.dto.SettleResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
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

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Weekly settlement on a real Postgres with the real services and transactions. Every test builds its own league
 * in its own NFL season (so scoreboard and stat rows never collide): four teams, a two-week schedule (weeks 5 and 6),
 * half-PPR scoring, and a fixed set of stat lines whose scores are worked out by hand below.
 *
 * <pre>
 * Team totals under half PPR, each team being the starters of one NFL team (KC, DEN, BUF, MIA):
 *   T1 (KC)  QB 20 + WR (15 - 0.5*6 = 12) + K (2 short FG 6 + 1 FG 40-49 4 + 2 PAT 2 = 12) + DEF 8 = 52
 *   T2 (DEN) same lines = 52
 *   T3 (BUF) QB 15 + WR (10 - 0.5*4 = 8) + K (1 short FG 3 + 1 PAT 1 = 4) + DEF 13 = 40
 *   T4 (MIA) QB 10 + WR (8 - 0.5*2 = 7) + K (1 short FG 3 - 1 miss = 2) + DEF 11 = 30
 * Week 5: T1 v T2, T3 v T4.   Week 6: T1 v T3, T2 v T4.
 * </pre>
 */
class WeeklySettlementIT extends PostgresIT {

    @Configuration
    @Import({SqlLoader.class, SeasonRepository.class, SettlementRepository.class, LeagueEventRepository.class,
            ScoringEngine.class, WeeklySettlementService.class, SeasonService.class})
    static class Config {
        @Bean DataSource appDataSource() {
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
    private static WeeklySettlementService settlement;
    private static SeasonService seasonService;
    private static SeasonRepository seasonRepo;

    private static int nextSeason = 2040;
    private static int nextExternalId = -5000;

    private static final String[] NFL_TEAMS = {"KC", "DEN", "BUF", "MIA"};

    @BeforeAll
    static void start() {
        openSchema();
        migrate("latest");
        ctx = new AnnotationConfigApplicationContext(Config.class);
        settlement = ctx.getBean(WeeklySettlementService.class);
        seasonService = ctx.getBean(SeasonService.class);
        seasonRepo = ctx.getBean(SeasonRepository.class);
        for (String key : NFL_TEAMS) {
            jdbc.update("""
                    insert into nfl_team_info (team_key, city, nickname, full_name, conference, division, bye_week,
                                               off_scheme, def_scheme, color1, color2, logo_url, wordmark_url)
                    values (?, 'c', 'n', ?, 'X', 'Y', 99, 'o', 'd', '#000', '#fff', 'l', 'w')""", key, key);
            jdbc.update("insert into nfl_defenses (team_abbr) values (?)", key);
        }
    }

    @AfterAll
    static void stop() {
        ctx.close();
        dropSchema();
    }

    // ---- fixture ----

    private record Fixture(int season, long league, List<UUID> teams, UUID[][] players, UUID[] defs) {
        UUID qb(int t) { return players[t][0]; }
        UUID wr(int t) { return players[t][1]; }
        UUID k(int t) { return players[t][2]; }
    }

    /** League + teams + rosters + lineups for weeks 5 and 6 + matchups + scoreboard (state given) + no stats yet. */
    private Fixture newFixture(String gameState) {
        int season = nextSeason++;
        long league = jdbc.queryForObject("""
                insert into fantasy_leagues (external_id, provider, season, league_name, visibility, join_policy,
                                             roster_size, num_teams, league_rules, status, num_weeks, start_week, current_week)
                values (?, 'SOB', ?, 'it', 'PRIVATE', 'OPEN', 4, 4, ?::jsonb, 'IN_SEASON', 2, 5, 5) returning league_id""",
                Long.class, nextExternalId--, season, rulesJson());
        List<UUID> teams = new ArrayList<>();
        UUID[][] players = new UUID[4][3];
        UUID[] defs = new UUID[4];
        for (int t = 0; t < 4; t++) {
            UUID team = jdbc.queryForObject("""
                    insert into fantasy_team_info (league_id, provider_team_id, tot_points, wins, losses, team_name, owner_name)
                    values (?, ?, 0, 0, 0, ?, 'o') returning user_team_id""", UUID.class, league, t + 1, "T" + (t + 1));
            teams.add(team);
            String[] positions = {"QB", "WR", "K"};
            for (int p = 0; p < 3; p++) {
                players[t][p] = newPlayer(NFL_TEAMS[t], positions[p]);
                jdbc.update("insert into fantasy_rosters (roster_id, player_id, is_starter) values (?, ?, true)", team, players[t][p]);
            }
            defs[t] = jdbc.queryForObject("select def_id from nfl_defenses where team_abbr = ?", UUID.class, NFL_TEAMS[t]);
            jdbc.update("insert into fantasy_rosters (roster_id, def_id, is_starter) values (?, ?, true)", team, defs[t]);
            seasonRepo.snapshotLineup(team, season, 5);
        }
        matchupWeek(league, season, 5, teams.get(0), teams.get(1), teams.get(2), teams.get(3));
        matchupWeek(league, season, 6, teams.get(0), teams.get(2), teams.get(1), teams.get(3));
        // KC at DEN and BUF at MIA, every week of the two-week season
        for (int week : new int[]{5, 6}) {
            game(season, week, "DEN", "KC", gameState);
            game(season, week, "MIA", "BUF", gameState);
        }
        return new Fixture(season, league, teams, players, defs);
    }

    private void matchupWeek(long league, int season, int week, UUID h1, UUID a1, UUID h2, UUID a2) {
        long schedule = jdbc.queryForObject(
                "insert into fantasy_league_schedule (league_id, season, week) values (?, ?, ?) returning schedule_id",
                Long.class, league, season, week);
        jdbc.update("insert into schedule_matchups (schedule_id, home, away) values (?, ?, ?)", schedule, h1, a1);
        jdbc.update("insert into schedule_matchups (schedule_id, home, away) values (?, ?, ?)", schedule, h2, a2);
    }

    private static String rulesJson() {
        try {
            return new ObjectMapper().writeValueAsString(RulesetPresets.build(RosterPreset.STANDARD, ScoringPreset.HALF_PPR));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private UUID newPlayer(String nflTeam, String position) {
        UUID id = jdbc.queryForObject("insert into nfl_player_id_link default values returning player_id", UUID.class);
        jdbc.update("insert into nfl_player_info (player_id, team_key, position, active, full_name) values (?, ?, ?, true, ?)",
                id, nflTeam, position, position + " " + nflTeam);
        return id;
    }

    private static int gameSeq = 1;

    private void game(int season, int week, String home, String away, String state) {
        String status = switch (state) {
            case "post" -> "STATUS_FINAL";
            case "in" -> "STATUS_IN_PROGRESS";
            case "postponed" -> "STATUS_POSTPONED";
            default -> "STATUS_SCHEDULED";
        };
        String dbState = "postponed".equals(state) ? "post" : state;
        jdbc.update("""
                insert into nfl_scoreboard (gameid, season, week, game_datetime, game_state, game_status, period, gameclock,
                                            home_team, home_score, away_team, away_score)
                values (?, ?, ?, now(), ?, ?, 4, '0:00', ?, 0, ?, 0)""", gameSeq++, season, week, dbState, status, home, away);
    }

    /** Final stat lines for one fantasy team's NFL players and defense (see the table in the class comment). */
    private void finalStats(Fixture f, int t, int week) {
        double[][] qbWr = {{20, 15, 6}, {20, 15, 6}, {15, 10, 4}, {10, 8, 2}};
        int[][] kick = {{2, 1, 2, 0}, {2, 1, 2, 0}, {1, 0, 1, 0}, {1, 0, 0, 1}}; // short, 40s, pat, missed
        int[] def = {8, 8, 13, 11};
        stat(f, f.qb(t), week, qbWr[t][0], 0, true);
        stat(f, f.wr(t), week, qbWr[t][1], (int) qbWr[t][2], true);
        jdbc.update("""
                insert into nfl_player_weekly_stats (player_id, season, week, season_type, fantasy_points, fantasy_points_ppr,
                                                     fg_made_20_29, fg_made_40_49, pat_made, fg_missed)
                values (?, ?, ?, 'REG', 0, 0, ?, ?, ?, ?)""", f.k(t), f.season(), week, kick[t][0], kick[t][1], kick[t][2], kick[t][3]);
        defStat(f, t, week, def[t]);
    }

    private void stat(Fixture f, UUID player, int week, double ppr, int receptions, boolean finalRow) {
        jdbc.update("""
                insert into nfl_player_weekly_stats (player_id, season, week, season_type, receptions, fantasy_points, fantasy_points_ppr)
                values (?, ?, ?, 'REG', ?, ?, ?)""", player, f.season(), week, receptions, finalRow ? ppr : null, ppr);
    }

    private void defStat(Fixture f, int t, int week, double points) {
        jdbc.update("insert into nfl_defense_weekly_stats (def_id, season, week, fantasy_points_ppr) values (?, ?, ?, ?)",
                f.defs()[t], f.season(), week, points);
    }

    private void allFinal(Fixture f, int week) {
        for (int t = 0; t < 4; t++) {
            finalStats(f, t, week);
        }
    }

    // ---- reads ----

    private List<String> snapshot(Fixture f) {
        List<String> rows = new ArrayList<>();
        rows.addAll(jdbc.queryForList("""
                select m.matchup_id || '|' || s.week || '|' || coalesce(m.home_points::text, '-') || '|' || coalesce(m.away_points::text, '-')
                       || '|' || m.result || '|' || coalesce(m.settled_at::text, '-')
                from schedule_matchups m join fantasy_league_schedule s on s.schedule_id = m.schedule_id
                where s.league_id = ? order by m.matchup_id""", String.class, f.league()));
        rows.addAll(jdbc.queryForList("""
                select user_team_id || '|' || wins || '|' || losses || '|' || ties || '|' || tot_points || '|' || points_against
                from fantasy_team_info where league_id = ? order by user_team_id""", String.class, f.league()));
        rows.addAll(jdbc.queryForList("""
                select team_id || '|' || week || '|' || coalesce(player_id::text, def_id::text) || '|' || is_starter
                from fantasy_lineup_weekly w join fantasy_team_info t on t.user_team_id = w.team_id
                where t.league_id = ? order by 1""", String.class, f.league()));
        rows.add(jdbc.queryForObject("select status || '|' || current_week from fantasy_leagues where league_id = ?",
                String.class, f.league()));
        rows.add("events|" + jdbc.queryForObject("select count(*) from league_events where league_id = ?", Integer.class, f.league()));
        return rows;
    }

    private Map<String, Object> matchup(Fixture f, int week, int teamIndex) {
        UUID team = f.teams().get(teamIndex);
        return jdbc.queryForMap("""
                select m.home_points, m.away_points, m.result, m.home, m.away
                from schedule_matchups m join fantasy_league_schedule s on s.schedule_id = m.schedule_id
                where s.league_id = ? and s.week = ? and (m.home = ? or m.away = ?)""", f.league(), week, team, team);
    }

    private static void assertNum(Object value, String expected) {
        assertThat(new BigDecimal(value.toString())).isEqualByComparingTo(expected);
    }

    private String leagueState(Fixture f) {
        return jdbc.queryForObject("select status || '|' || current_week from fantasy_leagues where league_id = ?",
                String.class, f.league());
    }

    // ---- tests ----

    @Test
    void settlingAFinishedWeekScoresTheMatchupsRanksTheTeamsAndMovesOn() {
        Fixture f = newFixture("post");
        allFinal(f, 5);

        SettleResponse result = settlement.settleWeek(f.season(), 5);

        assertThat(result.skipped()).isEmpty();
        assertThat(result.settled()).containsExactly(new SettleResponse.Settled(f.league(), 5, 6, "IN_SEASON"));

        // T1 v T2: 52 - 52 tie.  T3 v T4: 40 - 30, home wins.
        Map<String, Object> tie = matchup(f, 5, 0);
        assertNum(tie.get("home_points"), "52");
        assertNum(tie.get("away_points"), "52");
        assertThat(tie.get("result")).isEqualTo("T");
        Map<String, Object> win = matchup(f, 5, 2);
        assertNum(win.get("home_points"), "40");
        assertNum(win.get("away_points"), "30");
        assertThat(win.get("result")).isEqualTo("H");
        assertThat(jdbc.queryForObject("select count(*) from schedule_matchups m join fantasy_league_schedule s on s.schedule_id = m.schedule_id where s.league_id = ? and s.week = 6 and m.settled_at is not null",
                Integer.class, f.league())).isZero();

        List<StandingDto> table = seasonService.standings(f.league());
        // T3 1-0 first; then the two ties on points (T1, T2 by team id); T4 last
        assertThat(table.get(0).teamName()).isEqualTo("T3");
        assertThat(table.get(3).teamName()).isEqualTo("T4");
        StandingDto t1 = table.stream().filter(s -> s.teamName().equals("T1")).findFirst().orElseThrow();
        assertThat(t1.wins() + "-" + t1.losses() + "-" + t1.ties()).isEqualTo("0-0-1");
        assertThat(t1.pointsFor()).isEqualByComparingTo("52");
        assertThat(t1.pointsAgainst()).isEqualByComparingTo("52");
        StandingDto t4 = table.get(3);
        assertThat(t4.wins() + "-" + t4.losses() + "-" + t4.ties()).isEqualTo("0-1-0");
        assertThat(t4.pointsFor()).isEqualByComparingTo("30");
        assertThat(t4.pointsAgainst()).isEqualByComparingTo("40");

        assertThat(leagueState(f)).isEqualTo("IN_SEASON|6");
        // week 5's lineup (4 teams x 4 starters) was copied to week 6
        assertThat(jdbc.queryForObject("""
                select count(*) from fantasy_lineup_weekly w join fantasy_team_info t on t.user_team_id = w.team_id
                where t.league_id = ? and w.week = 6 and w.is_starter""", Integer.class, f.league())).isEqualTo(16);
        assertThat(jdbc.queryForObject("select count(*) from league_events where league_id = ? and event_type = 'WEEK_SETTLED'",
                Integer.class, f.league())).isEqualTo(1);
    }

    @Test
    void settlingTwiceChangesNothingTheSecondTime() {
        Fixture f = newFixture("post");
        allFinal(f, 5);
        settlement.settleWeek(f.season(), 5);
        List<String> before = snapshot(f);

        SettleResponse again = settlement.settleWeek(f.season(), 5);

        assertThat(again.settled()).isEmpty();
        assertThat(again.skipped()).isEmpty();
        assertThat(snapshot(f)).isEqualTo(before);
    }

    @Test
    void aWeekNobodyIsWaitingOnIsAnEmptyOk_andALeagueBehindIsLeftAlone() {
        Fixture f = newFixture("post");
        allFinal(f, 6);
        List<String> before = snapshot(f);

        SettleResponse result = settlement.settleWeek(f.season(), 6); // the league is still on week 5

        assertThat(result.settled()).isEmpty();
        assertThat(result.skipped()).isEmpty();
        assertThat(snapshot(f)).isEqualTo(before);
    }

    private void assertSkippedAndUntouched(Fixture f, String reason) {
        List<String> before = snapshot(f);
        int statRows = jdbc.queryForObject("select count(*) from nfl_player_weekly_stats where season = ?", Integer.class, f.season());

        SettleResponse result = settlement.settleWeek(f.season(), 5);

        assertThat(result.settled()).isEmpty();
        assertThat(result.skipped()).containsExactly(new SettleResponse.Skipped(f.league(), reason));
        assertThat(snapshot(f)).isEqualTo(before);
        assertThat(jdbc.queryForObject("select count(*) from nfl_player_weekly_stats where season = ?", Integer.class, f.season()))
                .isEqualTo(statRows);
    }

    @Test
    void aGameStillInProgressBlocksTheWeek() {
        Fixture f = newFixture("post");
        allFinal(f, 5);
        jdbc.update("update nfl_scoreboard set game_state = 'in', game_status = 'STATUS_IN_PROGRESS' where season = ? and week = 5 and home_team = 'MIA'",
                f.season());

        assertSkippedAndUntouched(f, "GAMES_NOT_FINAL");
    }

    @Test
    void aPostponedGameBlocksTheWeek() {
        Fixture f = newFixture("post");
        allFinal(f, 5);
        jdbc.update("update nfl_scoreboard set game_status = 'STATUS_POSTPONED' where season = ? and week = 5 and home_team = 'DEN'",
                f.season());

        assertSkippedAndUntouched(f, "GAMES_NOT_FINAL");
    }

    @Test
    void aWeekWithNoGamesLoadedCannotBeSettled() {
        Fixture f = newFixture("post");
        allFinal(f, 5);
        jdbc.update("delete from nfl_scoreboard where season = ? and week = 5", f.season());

        assertSkippedAndUntouched(f, "GAMES_NOT_FINAL");
    }

    @Test
    void aStarterWhoOnlyHasALiveRowBlocksTheWeek() {
        Fixture f = newFixture("post");
        allFinal(f, 5);
        jdbc.update("update nfl_player_weekly_stats set fantasy_points = null where player_id = ? and week = 5", f.qb(2));

        assertSkippedAndUntouched(f, "STATS_NOT_FINAL");
    }

    @Test
    void aDefenseWithNoRowBlocksTheWeek() {
        Fixture f = newFixture("post");
        allFinal(f, 5);
        jdbc.update("delete from nfl_defense_weekly_stats where def_id = ? and week = 5", f.defs()[1]);

        assertSkippedAndUntouched(f, "STATS_NOT_FINAL");
    }

    @Test
    void finalStatsNotLoadedYetBlocksTheWeek_butAnInactivePlayerWithTheTeamsStatsInScoresZero() {
        // no final rows at all for MIA: the missing rows mean "not loaded", not "did not play"
        Fixture f = newFixture("post");
        allFinal(f, 5);
        jdbc.update("delete from nfl_player_weekly_stats where week = 5 and player_id in (?, ?, ?)", f.qb(3), f.wr(3), f.k(3));
        assertSkippedAndUntouched(f, "STATS_NOT_FINAL");

        // MIA's stats arrive for two of its players; the third (the WR) simply did not play
        stat(f, f.qb(3), 5, 10, 0, true);
        jdbc.update("""
                insert into nfl_player_weekly_stats (player_id, season, week, season_type, fantasy_points, fantasy_points_ppr, fg_made_20_29, fg_missed)
                values (?, ?, 5, 'REG', 0, 0, 1, 1)""", f.k(3), f.season());
        SettleResponse result = settlement.settleWeek(f.season(), 5);

        assertThat(result.settled()).hasSize(1);
        // T4 now scores QB 10 + K (3 - 1) + DEF 11 = 23 with the WR at 0
        assertNum(matchup(f, 5, 3).get("away_points"), "23");
    }

    @Test
    void aStarterOnABye_scoresZeroAndDoesNotBlock() {
        Fixture f = newFixture("post");
        allFinal(f, 5);
        // MIA and BUF do not play in week 5
        jdbc.update("delete from nfl_scoreboard where season = ? and week = 5 and home_team = 'MIA'", f.season());
        jdbc.update("delete from nfl_player_weekly_stats where week = 5 and player_id in (?, ?, ?)", f.qb(2), f.wr(2), f.k(2));
        jdbc.update("delete from nfl_player_weekly_stats where week = 5 and player_id in (?, ?, ?)", f.qb(3), f.wr(3), f.k(3));
        jdbc.update("delete from nfl_defense_weekly_stats where week = 5 and def_id in (?, ?)", f.defs()[2], f.defs()[3]);

        SettleResponse result = settlement.settleWeek(f.season(), 5);

        assertThat(result.settled()).hasSize(1);
        Map<String, Object> m = matchup(f, 5, 2);
        assertNum(m.get("home_points"), "0");
        assertNum(m.get("away_points"), "0");
        assertThat(m.get("result")).isEqualTo("T");
    }

    @Test
    void twoCallsAtOnceSettleTheWeekOnlyOnce() throws Exception {
        Fixture f = newFixture("post");
        allFinal(f, 5);
        int threads = 4;
        CountDownLatch go = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Future<SettleResponse>> calls = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            Callable<SettleResponse> call = () -> {
                go.await();
                return settlement.settleWeek(f.season(), 5);
            };
            calls.add(pool.submit(call));
        }
        go.countDown();
        int settled = 0;
        for (Future<SettleResponse> c : calls) {
            SettleResponse r = c.get();
            assertThat(r.skipped()).isEmpty();
            settled += r.settled().size();
        }
        pool.shutdown();

        assertThat(settled).isEqualTo(1);
        assertThat(leagueState(f)).isEqualTo("IN_SEASON|6");
        assertThat(jdbc.queryForObject("""
                select count(*) from fantasy_lineup_weekly w join fantasy_team_info t on t.user_team_id = w.team_id
                where t.league_id = ? and w.week = 6""", Integer.class, f.league())).isEqualTo(16);
        assertThat(jdbc.queryForObject("select count(*) from league_events where league_id = ? and event_type = 'WEEK_SETTLED'",
                Integer.class, f.league())).isEqualTo(1);
        assertThat(seasonService.standings(f.league()).stream().mapToInt(s -> s.wins() + s.losses() + s.ties()).sum()).isEqualTo(4);
    }

    @Test
    void oneLeaguesFailureIsReportedAndTheOtherLeagueStillSettles() {
        Fixture a = newFixture("post");
        allFinal(a, 5);
        // a second league on the same NFL week and the same stat lines (its own rosters)
        Fixture b = newFixtureOnSeason(a);
        jdbc.execute("""
                create or replace function it_fail_for_league() returns trigger as $$
                begin
                  if new.settled_at is not null and (select league_id from fantasy_league_schedule where schedule_id = new.schedule_id) = %d then
                    raise exception 'injected failure';
                  end if;
                  return new;
                end; $$ language plpgsql""".formatted(a.league()));
        jdbc.execute("create trigger it_fail before update on schedule_matchups for each row execute function it_fail_for_league()");
        try {
            List<String> beforeA = snapshot(a);

            SettleResponse result = settlement.settleWeek(a.season(), 5);

            assertThat(result.skipped()).containsExactly(new SettleResponse.Skipped(a.league(), "ERROR"));
            assertThat(result.settled()).containsExactly(new SettleResponse.Settled(b.league(), 5, 6, "IN_SEASON"));
            assertThat(snapshot(a)).isEqualTo(beforeA); // A rolled back completely
            assertThat(leagueState(b)).isEqualTo("IN_SEASON|6");
        } finally {
            jdbc.execute("drop trigger if exists it_fail on schedule_matchups");
        }
    }

    /** A second league in the same season, sharing the NFL games and the players' stats of {@code a}. */
    private Fixture newFixtureOnSeason(Fixture a) {
        long league = jdbc.queryForObject("""
                insert into fantasy_leagues (external_id, provider, season, league_name, visibility, join_policy,
                                             roster_size, num_teams, league_rules, status, num_weeks, start_week, current_week)
                values (?, 'SOB', ?, 'it2', 'PRIVATE', 'OPEN', 4, 4, ?::jsonb, 'IN_SEASON', 2, 5, 5) returning league_id""",
                Long.class, nextExternalId--, a.season(), rulesJson());
        List<UUID> teams = new ArrayList<>();
        for (int t = 0; t < 4; t++) {
            UUID team = jdbc.queryForObject("""
                    insert into fantasy_team_info (league_id, provider_team_id, tot_points, wins, losses, team_name, owner_name)
                    values (?, ?, 0, 0, 0, ?, 'o') returning user_team_id""", UUID.class, league, t + 1, "U" + (t + 1));
            teams.add(team);
            for (int p = 0; p < 3; p++) {
                jdbc.update("insert into fantasy_rosters (roster_id, player_id, is_starter) values (?, ?, true)", team, a.players()[t][p]);
            }
            jdbc.update("insert into fantasy_rosters (roster_id, def_id, is_starter) values (?, ?, true)", team, a.defs()[t]);
            seasonRepo.snapshotLineup(team, a.season(), 5);
        }
        matchupWeek(league, a.season(), 5, teams.get(0), teams.get(1), teams.get(2), teams.get(3));
        matchupWeek(league, a.season(), 6, teams.get(0), teams.get(2), teams.get(1), teams.get(3));
        return new Fixture(a.season(), league, teams, a.players(), a.defs());
    }

    @Test
    void theLastWeekCompletesTheSeasonAndFreezesTheCurrentWeek_andMembersSeeTheFinalTable() {
        Fixture f = newFixture("post");
        allFinal(f, 5);
        allFinal(f, 6);

        settlement.settleWeek(f.season(), 5);
        SettleResponse last = settlement.settleWeek(f.season(), 6);

        assertThat(last.settled()).containsExactly(new SettleResponse.Settled(f.league(), 6, 6, "REGULAR_SEASON_COMPLETE"));
        assertThat(leagueState(f)).isEqualTo("REGULAR_SEASON_COMPLETE|6");
        // nothing was copied past the last scheduled week
        assertThat(jdbc.queryForObject("""
                select count(*) from fantasy_lineup_weekly w join fantasy_team_info t on t.user_team_id = w.team_id
                where t.league_id = ? and w.week = 7""", Integer.class, f.league())).isZero();

        // week 6: T1 52 v T3 40 (home wins), T2 52 v T4 30 (home wins)
        List<MatchupDto> week6 = seasonService.matchups(f.league(), 6).matchups();
        assertThat(week6).extracting(MatchupDto::result).containsExactly("H", "H");
        assertThat(week6.get(0).homePoints()).isEqualByComparingTo("52");
        assertThat(week6.get(0).settledAt()).isNotNull();

        // final table: T1 1W 1T (pf 104, pa 92), T2 1W 1T (104, 82), T3 1W 1L (80, 82), T4 0-2 (60, 92)
        List<StandingDto> table = seasonService.standings(f.league());
        assertThat(table).extracting(StandingDto::teamName).containsExactlyInAnyOrder("T1", "T2", "T3", "T4");
        assertThat(table.get(0).teamName()).isIn("T1", "T2");
        assertThat(table.get(1).teamName()).isIn("T1", "T2");
        assertThat(table.get(2).teamName()).isEqualTo("T3");
        assertThat(table.get(3).teamName()).isEqualTo("T4");
        StandingDto t3 = table.get(2);
        assertThat(t3.wins() + "-" + t3.losses() + "-" + t3.ties()).isEqualTo("1-1-0");
        assertThat(t3.pointsFor()).isEqualByComparingTo("80");
        assertThat(t3.pointsAgainst()).isEqualByComparingTo("82");
        StandingDto t4 = table.get(3);
        assertThat(t4.pointsFor()).isEqualByComparingTo("60");
        assertThat(t4.pointsAgainst()).isEqualByComparingTo("92");
        StandingDto first = table.get(0);
        assertThat(first.pointsFor().add(table.get(1).pointsFor())).isEqualByComparingTo("208");

        // and asking again does nothing
        List<String> before = snapshot(f);
        assertThat(settlement.settleWeek(f.season(), 6).settled()).isEmpty();
        assertThat(snapshot(f)).isEqualTo(before);
    }
}
