package com.example.StartOrBenchAPI.it;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.schedule.ImportedScheduleRepository;
import com.example.StartOrBenchAPI.fantasy.schedule.ImportedScheduleService;
import com.example.StartOrBenchAPI.fantasy.schedule.dto.FinalScoreDto;
import com.example.StartOrBenchAPI.fantasy.schedule.dto.MatchupUpdateDto;
import com.example.StartOrBenchAPI.fantasy.schedule.dto.SchedulePairingDto;
import com.example.StartOrBenchAPI.fantasy.season.SeasonRepository;
import com.example.StartOrBenchAPI.fantasy.season.SeasonService;
import com.example.StartOrBenchAPI.fantasy.season.dto.MatchupDto;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The pipeline's writes for imported leagues on a real Postgres: weekly pairings (with V25's one-game-per-week
 * trigger), then points and results through the coalescing update, read back through the matchups GET along with the
 * projected totals it sums from starters.
 */
class ImportedScheduleIT extends PostgresIT {

    @Configuration
    @EnableTransactionManagement
    @Import({SqlLoader.class, ImportedScheduleRepository.class, ImportedScheduleService.class,
            SeasonRepository.class, SeasonService.class})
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
        @Bean PlatformTransactionManager txManager(DataSource ds) { return new DataSourceTransactionManager(ds); }
        @Bean ObjectMapper objectMapper() { return new ObjectMapper(); }
    }

    private static AnnotationConfigApplicationContext ctx;
    private static ImportedScheduleService schedule;
    private static SeasonService seasonService;

    private static int nextExternalId = -7000;

    @BeforeAll
    static void start() {
        openSchema();
        migrate("latest");
        ctx = new AnnotationConfigApplicationContext(Config.class);
        schedule = ctx.getBean(ImportedScheduleService.class);
        seasonService = ctx.getBean(SeasonService.class);
        jdbc.update("""
                insert into nfl_team_info (team_key, city, nickname, full_name, conference, division, bye_week,
                                           off_scheme, def_scheme, color1, color2, logo_url, wordmark_url)
                values ('KC', 'c', 'n', 'KC', 'X', 'Y', 99, 'o', 'd', '#000', '#fff', 'l', 'w')""");
    }

    @AfterAll
    static void stop() {
        ctx.close();
        dropSchema();
    }

    private record League(long id, List<UUID> teams) {}

    private League newLeague(String provider) {
        long league = jdbc.queryForObject("""
                insert into fantasy_leagues (external_id, provider, season, league_name, visibility, join_policy,
                                             roster_size, num_teams, league_rules, current_week)
                values (?, ?, 2026, 'it', 'PRIVATE', 'OPEN', 4, 4, '{}'::jsonb, 8) returning league_id""",
                Long.class, nextExternalId--, provider);
        List<UUID> teams = new ArrayList<>();
        for (int t = 1; t <= 4; t++) {
            teams.add(jdbc.queryForObject("""
                    insert into fantasy_team_info (league_id, provider_team_id, tot_points, wins, losses, team_name, owner_name)
                    values (?, ?, 0, 0, 0, ?, 'o') returning user_team_id""", UUID.class, league, t, "T" + t));
        }
        return new League(league, teams);
    }

    private static SchedulePairingDto game(League l, int week, int home, int away) {
        return new SchedulePairingDto(l.id(), 2026, week, l.teams().get(home), l.teams().get(away));
    }

    private static List<MatchupDto> week(League l, int week) {
        return seasonService.matchups(l.id(), week).matchups();
    }

    @Test
    void pairings_preloadIsIdempotentAndAnEditReplacesTheWeek() {
        League l = newLeague("sleeper");
        List<SchedulePairingDto> season = List.of(game(l, 8, 0, 1), game(l, 8, 2, 3), game(l, 9, 0, 2), game(l, 9, 1, 3));

        assertThat(schedule.replacePairings(season)).isEqualTo(4);
        assertThat(schedule.replacePairings(season)).isZero();
        assertThat(week(l, 8)).extracting(MatchupDto::homeTeamName).containsExactly("T1", "T3");

        // every team changes opponent; the stale games go first, so the one-game-per-week trigger never fires
        assertThat(schedule.replacePairings(List.of(game(l, 8, 0, 3), game(l, 8, 1, 2)))).isEqualTo(2);
        assertThat(week(l, 8)).extracting(MatchupDto::homeTeamName, MatchupDto::awayTeamName)
                .containsExactlyInAnyOrder(org.assertj.core.groups.Tuple.tuple("T1", "T4"),
                        org.assertj.core.groups.Tuple.tuple("T2", "T3"));
        assertThat(week(l, 9)).hasSize(2);
    }

    @Test
    void recordFinals_findsGamesByWeekAndHomeAndSettlesThem() {
        League l = newLeague("sleeper");
        schedule.replacePairings(List.of(game(l, 1, 0, 1), game(l, 1, 2, 3), game(l, 2, 0, 2)));

        assertThat(schedule.recordFinals(l.id(), 2026, List.of(
                new FinalScoreDto(1, l.teams().get(0), new BigDecimal("120.50"), new BigDecimal("99.25")),
                new FinalScoreDto(1, l.teams().get(2), new BigDecimal("88"), new BigDecimal("101.10"))))).isEqualTo(2);

        assertThat(week(l, 1)).extracting(MatchupDto::result).containsExactly("H", "A");
        assertThat(week(l, 1).get(0).homePoints()).isEqualByComparingTo("120.50");
        assertThat(week(l, 1).get(0).settledAt()).isNotNull();
        assertThat(week(l, 2).get(0).result()).isEqualTo("P");
    }

    @Test
    void matchupUpdates_pointsAndAResultNeverClearEachOther() {
        League l = newLeague("espn");
        schedule.replacePairings(List.of(game(l, 8, 0, 1)));
        long id = week(l, 8).get(0).matchupId();

        assertThat(schedule.updateMatchups(List.of(
                new MatchupUpdateDto(id, new BigDecimal("88.40"), new BigDecimal("102.10"), null)))).isEqualTo(1);
        schedule.updateMatchups(List.of(new MatchupUpdateDto(id, null, new BigDecimal("104.00"), null)));

        MatchupDto game = week(l, 8).get(0);
        assertThat(game.homePoints()).isEqualByComparingTo("88.40");
        assertThat(game.awayPoints()).isEqualByComparingTo("104.00");
        assertThat(game.result()).isEqualTo("P");
        assertThat(game.settledAt()).isNull();
    }

    private UUID starter(UUID team, boolean starting) {
        UUID player = jdbc.queryForObject("insert into nfl_player_id_link default values returning player_id", UUID.class);
        jdbc.update("insert into nfl_player_info (player_id, team_key, position, active, full_name) values (?, 'KC', 'WR', true, 'p')",
                player);
        jdbc.update("insert into fantasy_rosters (roster_id, player_id, is_starter) values (?, ?, ?)", team, player, starting);
        return player;
    }

    private void project(UUID player, int week, String points) {
        jdbc.update("insert into nfl_player_projected_stats (player_id, season, week, proj_points) values (?, 2026, ?, ?)",
                player, week, new BigDecimal(points));
    }

    @Test
    void projections_areSummedOnReadForUnsettledWeeksOnly() {
        League l = newLeague("sleeper");
        schedule.replacePairings(List.of(game(l, 7, 0, 1), game(l, 8, 0, 1), game(l, 9, 0, 1)));
        UUID a = starter(l.teams().get(0), true), b = starter(l.teams().get(0), true);
        UUID bench = starter(l.teams().get(0), false);
        starter(l.teams().get(1), true);                                     // the away side's only starter
        project(a, 7, "15");
        project(a, 8, "20.5");
        project(b, 8, "11.25");
        project(bench, 8, "30");
        project(a, 9, "9");
        schedule.updateMatchups(List.of(new MatchupUpdateDto(week(l, 7).get(0).matchupId(),
                new BigDecimal("120"), new BigDecimal("99"), "H")));

        MatchupDto current = week(l, 8).get(0);
        assertThat(current.homeProjected()).isEqualByComparingTo("31.75");   // bench player left out
        assertThat(current.awayProjected()).isNull();                         // no starter projected yet
        assertThat(week(l, 9).get(0).homeProjected()).isEqualByComparingTo("9");
        assertThat(week(l, 7).get(0).homeProjected()).isNull();               // settled: no projection
    }

    @Test
    void matchupUpdates_aDecidedResultStampsSettledAtOnce() {
        League l = newLeague("sleeper");
        schedule.replacePairings(List.of(game(l, 8, 0, 1)));
        long id = week(l, 8).get(0).matchupId();

        schedule.updateMatchups(List.of(new MatchupUpdateDto(id, new BigDecimal("120"), new BigDecimal("99"), "H")));
        Timestamp first = jdbc.queryForObject("select settled_at from schedule_matchups where matchup_id = ?", Timestamp.class, id);
        schedule.updateMatchups(List.of(new MatchupUpdateDto(id, new BigDecimal("121"), null, "H")));

        assertThat(first).isNotNull();
        assertThat(jdbc.queryForObject("select settled_at from schedule_matchups where matchup_id = ?", Timestamp.class, id))
                .isEqualTo(first);
        assertThat(week(l, 8).get(0).result()).isEqualTo("H");
    }

    @Test
    void nativeLeagues_areNeverWritten() {
        League l = newLeague("SOB");
        assertThatThrownBy(() -> schedule.replacePairings(List.of(game(l, 8, 0, 1))))
                .isInstanceOf(IllegalArgumentException.class);

        long scheduleId = jdbc.queryForObject("""
                insert into fantasy_league_schedule (league_id, season, week) values (?, 2026, 8) returning schedule_id""",
                Long.class, l.id());
        long id = jdbc.queryForObject("insert into schedule_matchups (schedule_id, home, away) values (?, ?, ?) returning matchup_id",
                Long.class, scheduleId, l.teams().get(0), l.teams().get(1));

        assertThat(schedule.updateMatchups(List.of(new MatchupUpdateDto(id, new BigDecimal("50"), null, "H")))).isZero();
        assertThat(jdbc.queryForObject("select result from schedule_matchups where matchup_id = ?", String.class, id))
                .isEqualTo("P");
    }
}
