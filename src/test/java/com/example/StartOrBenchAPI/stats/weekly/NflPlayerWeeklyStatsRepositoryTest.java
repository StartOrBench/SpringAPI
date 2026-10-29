package com.example.StartOrBenchAPI.stats.weekly;

import com.example.StartOrBenchAPI.stats.weekly.dto.RecentWeeklyStatsDto;
import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.stats.StatsFixtures;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerLivePointsDto;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerWeeklyLiveStatsDto;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerWeeklyStatsDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NflPlayerWeeklyStatsRepositoryTest {

    @Mock private JdbcTemplate jdbc;
    @Mock private NamedParameterJdbcTemplate namedJdbc;
    @Mock private SqlLoader sqlLoader;

    private NflPlayerWeeklyStatsRepository repo;

    private static final UUID PLAYER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @BeforeEach
    void setUp() {
        lenient().when(sqlLoader.load(anyString())).thenReturn("");
        repo = new NflPlayerWeeklyStatsRepository(jdbc, namedJdbc, sqlLoader);
    }


    @Test
    void getAllPlayerWeeklyStats_returnsAllPlayersForSeasonAndWeek() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(2026), eq(5)))
                .thenReturn(List.of(StatsFixtures.weekly(PLAYER_ID, 2026, 5)));

        List<NflPlayerWeeklyStatsDto> results = repo.getAllPlayerWeeklyStats(2026, 5);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).playerId()).isEqualTo(PLAYER_ID);
        assertThat(results.get(0).season()).isEqualTo(2026);
        assertThat(results.get(0).week()).isEqualTo(5);
    }

    @Test
    void getAllPlayerWeeklyStats_noStats_returnsEmptyList() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(2026), eq(99)))
                .thenReturn(List.of());

        assertThat(repo.getAllPlayerWeeklyStats(2026, 99)).isEmpty();
    }

    @Test
    void getLivePoints_returnsPlayerIdAndFantasyPointsForSeasonAndWeek() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(2026), eq(5)))
                .thenReturn(List.of(new NflPlayerLivePointsDto(PLAYER_ID, new java.math.BigDecimal("9.4"))));

        List<NflPlayerLivePointsDto> results = repo.getLivePoints(2026, 5);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).playerId()).isEqualTo(PLAYER_ID);
        assertThat(results.get(0).fantasyPointsPpr()).isEqualByComparingTo("9.4");
    }

    @Test
    void getLivePoints_noRowsYet_returnsEmptyList() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(2026), eq(99)))
                .thenReturn(List.of());

        assertThat(repo.getLivePoints(2026, 99)).isEmpty();
    }

    @Test
    void getPlayerWeeklyStatsByPosition_bindsParamsInSqlOrderWithOffset() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(2026), eq(2026), eq(5), eq("QB"), eq(10), eq(20)))
                .thenReturn(List.of());

        assertThat(repo.getPlayerWeeklyStatsByPosition(2026, 5, "QB", 2, 10)).isEmpty();
        verify(jdbc).query(anyString(), any(RowMapper.class), eq(2026), eq(2026), eq(5), eq("QB"), eq(10), eq(20));
    }

    @Test
    void getPlayerWeeklyStatsByPosition_rejectsBadPageOrSize() {
        assertThatThrownBy(() -> repo.getPlayerWeeklyStatsByPosition(2026, 5, "QB", -1, 25))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> repo.getPlayerWeeklyStatsByPosition(2026, 5, "QB", 0, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> repo.getPlayerWeeklyStatsByPosition(2026, 5, "QB", 0, 101))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void upsertBatch_loadsTheUpsertSqlBatchesEveryRowAndSumsCounts() {
        when(sqlLoader.load("/upserts/nfl_player_weekly_stats.sql")).thenReturn("UPSERT");
        when(namedJdbc.batchUpdate(eq("UPSERT"), any(SqlParameterSource[].class))).thenReturn(new int[]{1, 1});

        int written = repo.upsertBatch(List.of(
                StatsFixtures.weekly(PLAYER_ID, 2026, 6, Map.of("passingYards", 312)),
                StatsFixtures.weekly(PLAYER_ID, 2026, 7)));

        assertThat(written).isEqualTo(2);
        ArgumentCaptor<SqlParameterSource[]> batch = ArgumentCaptor.forClass(SqlParameterSource[].class);
        verify(namedJdbc).batchUpdate(eq("UPSERT"), batch.capture());
        assertThat(batch.getValue()).hasSize(2);
        assertThat(batch.getValue()[0].getValue("passingYards")).isEqualTo(312);
        assertThat(batch.getValue()[0].getValue("fgMade60Plus")).isNull();          // null binds as SQL NULL
        assertThat(batch.getValue()[1].getValue("week")).isEqualTo(7);
    }

    @Test
    void upsertLiveBatch_loadsTheLiveSqlAndBindsByName() {
        when(sqlLoader.load("/upserts/nfl_player_weekly_stats_live.sql")).thenReturn("LIVE");
        when(namedJdbc.batchUpdate(eq("LIVE"), any(SqlParameterSource[].class))).thenReturn(new int[]{1});

        int written = repo.upsertLiveBatch(List.of(StatsFixtures.record(NflPlayerWeeklyLiveStatsDto.class,
                Map.of("playerId", PLAYER_ID, "season", 2026, "week", 7, "passingYards", 288))));

        assertThat(written).isEqualTo(1);
        ArgumentCaptor<SqlParameterSource[]> batch = ArgumentCaptor.forClass(SqlParameterSource[].class);
        verify(namedJdbc).batchUpdate(eq("LIVE"), batch.capture());
        assertThat(batch.getValue()[0].getValue("passingYards")).isEqualTo(288);
        assertThat(batch.getValue()[0].hasValue("passingEpa")).isFalse();          // live never sends nflverse-only columns
    }

    @Test
    void getRecentPlayerWeeklyStats_bindsSeasonWindowAndPositionTwice() {
        var row = new RecentWeeklyStatsDto(StatsFixtures.weekly(PLAYER_ID, 2026, 5), "WR", "Test Receiver");
        when(sqlLoader.load("/stats/weekly/recentPlayerWeeklyStats.sql")).thenReturn("recent");
        when(jdbc.query(eq("recent"), any(RowMapper.class), eq(2026), eq(1), eq(5), eq("WR"), eq("WR")))
                .thenReturn(List.of(row));

        assertThat(repo.getRecentPlayerWeeklyStats(2026, 1, 5, "WR")).containsExactly(row);
    }

    @Test
    void getRecentPlayerWeeklyStats_nullPositionMeansAllPositions() {
        when(sqlLoader.load("/stats/weekly/recentPlayerWeeklyStats.sql")).thenReturn("recent");
        when(jdbc.query(eq("recent"), any(RowMapper.class), eq(2026), eq(2), eq(4), isNull(), isNull()))
                .thenReturn(List.of());

        assertThat(repo.getRecentPlayerWeeklyStats(2026, 2, 4, null)).isEmpty();
        verify(jdbc).query(eq("recent"), any(RowMapper.class), eq(2026), eq(2), eq(4), isNull(), isNull());
    }
}
