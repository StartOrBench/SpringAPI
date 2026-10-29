package com.example.StartOrBenchAPI.it;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.nflscores.NflScoresRepository;
import com.example.StartOrBenchAPI.nflscores.dto.NflScoresDto;
import com.example.StartOrBenchAPI.stats.weekly.NflPlayerWeeklyStatsRepository;
import com.example.StartOrBenchAPI.stats.weekly.dto.RecentWeeklyStatsDto;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The two ML-service reads against a real Postgres: the windowed all-position weekly stats (REG rows only, joined to
 * nfl_player_info for position and name, optional case-insensitive position filter) and the scoreboard by week.
 */
class RecentStatsAndScoreboardIT extends PostgresIT {

    private static NflPlayerWeeklyStatsRepository statsRepo;
    private static NflScoresRepository scoresRepo;

    private static UUID wr;
    private static UUID qb;
    private static UUID unknown;

    @BeforeAll
    static void seed() {
        openSchema();
        migrate("latest");
        NamedParameterJdbcTemplate namedJdbc = new NamedParameterJdbcTemplate(dataSource);
        statsRepo = new NflPlayerWeeklyStatsRepository(jdbc, namedJdbc, new SqlLoader());
        scoresRepo = new NflScoresRepository(new SqlLoader(), namedJdbc);

        wr = player("WR", "Wide Receiver");
        qb = player("QB", "Quarter Back");
        unknown = player(null, null);

        // wr: REG weeks 1-9 of 2026, 10 points more each week so a row can be told by its points
        for (int week = 1; week <= 9; week++) {
            weekly(wr, 2026, week, "REG", "KC", "LV", week * 10);
        }
        // qb: REG weeks 5 and 7, a live-only row (no season_type/team yet) in week 6, a 2025 row and a postseason row
        weekly(qb, 2026, 5, "REG", "KC", "LV", 50);
        weekly(qb, 2026, 7, "REG", "KC", "LV", 70);
        jdbc.update("insert into nfl_player_weekly_stats (player_id, season, week, fantasy_points_ppr) values (?, 2026, 6, 60)", qb);
        weekly(qb, 2025, 5, "REG", "KC", "LV", 99);
        weekly(qb, 2026, 19, "POST", "KC", "LV", 99);
        // a player with no position or name still comes back, with those fields null
        weekly(unknown, 2026, 4, "REG", "KC", "LV", 40);

        // scoreboard: week 5 inserted out of kickoff order, week 6 separate
        game(2L, 2026, 5, "2026-10-11T17:00:00Z", "KC", "LV");
        game(1L, 2026, 5, "2026-10-08T00:15:00Z", "CLE", "PIT");
        game(3L, 2026, 6, "2026-10-18T17:00:00Z", "BUF", "MIA");
        game(4L, 2025, 5, "2025-10-12T17:00:00Z", "DAL", "NYG");
    }

    @AfterAll
    static void cleanUp() {
        dropSchema();
    }

    @Test
    void window_allPositions_isOnlyTheRegRowsOfThoseWeeks_orderedByWeek() {
        // weeks 3..7 of 2026
        List<RecentWeeklyStatsDto> rows = statsRepo.getRecentPlayerWeeklyStats(2026, 3, 7, null);

        assertThat(rows).extracting(r -> r.stats().week()).containsExactly(3, 4, 4, 5, 5, 6, 7, 7);
        assertThat(rows).extracting(r -> r.stats().season()).containsOnly(2026);
        // the qb's live-only week 6 row (null season_type), the 2025 row and the postseason row are not here
        assertThat(rows).filteredOn(r -> r.stats().playerId().equals(qb)).extracting(r -> r.stats().week()).containsExactly(5, 7);
    }

    @Test
    void window_boundaryWeeksAreInclusive_andOutsideWeeksAreExcluded() {
        assertThat(statsRepo.getRecentPlayerWeeklyStats(2026, 3, 3, "WR"))
                .extracting(r -> r.stats().week()).containsExactly(3);
        assertThat(statsRepo.getRecentPlayerWeeklyStats(2026, 8, 9, "WR"))
                .extracting(r -> r.stats().week()).containsExactly(8, 9);
        assertThat(statsRepo.getRecentPlayerWeeklyStats(2026, 10, 18, null)).isEmpty();
    }

    @Test
    void rowsCarryPositionNameAndTheStatColumns() {
        RecentWeeklyStatsDto row = statsRepo.getRecentPlayerWeeklyStats(2026, 5, 5, "WR").get(0);

        assertThat(row.position()).isEqualTo("WR");
        assertThat(row.fullName()).isEqualTo("Wide Receiver");
        assertThat(row.stats().playerId()).isEqualTo(wr);
        assertThat(row.stats().team()).isEqualTo("KC");
        assertThat(row.stats().opponentTeam()).isEqualTo("LV");
        assertThat(row.stats().fantasyPointsPpr()).isEqualByComparingTo(new BigDecimal("50"));
        assertThat(row.stats().targets()).isNull();
    }

    @Test
    void positionFilter_isCaseInsensitive_andExcludesOtherPositionsAndNullPositions() {
        assertThat(statsRepo.getRecentPlayerWeeklyStats(2026, 1, 9, "wr"))
                .hasSize(9).extracting(RecentWeeklyStatsDto::position).containsOnly("WR");
        assertThat(statsRepo.getRecentPlayerWeeklyStats(2026, 1, 9, "QB"))
                .extracting(r -> r.stats().week()).containsExactly(5, 7);
        assertThat(statsRepo.getRecentPlayerWeeklyStats(2026, 1, 9, "TE")).isEmpty();
    }

    @Test
    void playerWithNoPositionOrName_isReturnedWhenUnfiltered_withNullFields() {
        RecentWeeklyStatsDto row = statsRepo.getRecentPlayerWeeklyStats(2026, 4, 4, null).stream()
                .filter(r -> r.stats().playerId().equals(unknown)).findFirst().orElseThrow();

        assertThat(row.position()).isNull();
        assertThat(row.fullName()).isNull();
    }

    @Test
    void emptyWindow_returnsNothing() {
        // beforeWeek=1 gives from=1 to=0
        assertThat(statsRepo.getRecentPlayerWeeklyStats(2026, 1, 0, null)).isEmpty();
    }

    @Test
    void scoreboardByWeek_returnsThatSeasonAndWeekOnly_inKickoffOrder() {
        List<NflScoresDto> week5 = scoresRepo.findByWeek(2026, 5);

        assertThat(week5).extracting(NflScoresDto::gameId).containsExactly(1L, 2L);
        assertThat(week5).extracting(NflScoresDto::homeTeam).containsExactly("CLE", "KC");
        assertThat(week5).extracting(NflScoresDto::awayTeam).containsExactly("PIT", "LV");
        assertThat(scoresRepo.findByWeek(2026, 6)).extracting(NflScoresDto::gameId).containsExactly(3L);
        assertThat(scoresRepo.findByWeek(2026, 12)).isEmpty();
    }

    private static UUID player(String position, String fullName) {
        UUID id = jdbc.queryForObject("insert into nfl_player_id_link default values returning player_id", UUID.class);
        jdbc.update("insert into nfl_player_info (player_id, position, active, full_name) values (?, ?, true, ?)",
                id, position, fullName);
        return id;
    }

    private static void weekly(UUID player, int season, int week, String seasonType, String team, String opponent, int ppr) {
        jdbc.update("""
                insert into nfl_player_weekly_stats (player_id, season, week, season_type, team, opponent_team, fantasy_points_ppr)
                values (?, ?, ?, ?, ?, ?, ?)""", player, season, week, seasonType, team, opponent, ppr);
    }

    private static void game(long id, int season, int week, String kickoff, String home, String away) {
        jdbc.update("""
                insert into nfl_scoreboard (gameid, season, week, game_datetime, game_state, game_status, period, gameclock,
                                            home_team, home_score, away_team, away_score)
                values (?, ?, ?, ?::timestamptz, 'pre', 'STATUS_SCHEDULED', 0, '15:00', ?, 0, ?, 0)""",
                id, season, week, kickoff, home, away);
    }
}
