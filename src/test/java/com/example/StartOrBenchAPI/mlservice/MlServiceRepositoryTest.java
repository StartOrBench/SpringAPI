package com.example.StartOrBenchAPI.mlservice;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.mlservice.dto.MlRecentWeeklyStatsDto;
import com.example.StartOrBenchAPI.nflscores.dto.NflScoresDto;
import com.example.StartOrBenchAPI.stats.StatsFixtures;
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

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MlServiceRepositoryTest {

    @Mock private JdbcTemplate jdbc;
    @Mock private NamedParameterJdbcTemplate namedJdbc;
    @Mock private SqlLoader sqlLoader;

    private MlServiceRepository repo;

    private static final UUID PLAYER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @BeforeEach
    void setUp() {
        // the "sql" handed to a template is its path, so the statements can be told apart
        lenient().when(sqlLoader.load(anyString())).thenAnswer(inv -> inv.getArgument(0));
        repo = new MlServiceRepository(jdbc, namedJdbc, sqlLoader);
    }

    @Test
    void findRecentWeeklyStats_bindsSeasonWindowAndPositionTwice() {
        var row = new MlRecentWeeklyStatsDto(StatsFixtures.weekly(PLAYER_ID, 2026, 5), "WR", "Test Receiver");
        when(jdbc.query(eq("/mlservice/recentPlayerWeeklyStats.sql"), any(RowMapper.class),
                eq(2026), eq(1), eq(5), eq("WR"), eq("WR"))).thenReturn(List.of(row));

        assertThat(repo.findRecentWeeklyStats(2026, 1, 5, "WR")).containsExactly(row);
    }

    @Test
    void findRecentWeeklyStats_nullPositionMeansAllPositions() {
        when(jdbc.query(eq("/mlservice/recentPlayerWeeklyStats.sql"), any(RowMapper.class),
                eq(2026), eq(2), eq(4), isNull(), isNull())).thenReturn(List.of());

        assertThat(repo.findRecentWeeklyStats(2026, 2, 4, null)).isEmpty();
        verify(jdbc).query(eq("/mlservice/recentPlayerWeeklyStats.sql"), any(RowMapper.class),
                eq(2026), eq(2), eq(4), isNull(), isNull());
    }

    @Test
    void findScoreboardByWeek_bindsSeasonAndWeekByName() {
        ArgumentCaptor<SqlParameterSource> params = ArgumentCaptor.forClass(SqlParameterSource.class);
        var game = new NflScoresDto(7L, 2026, 5, OffsetDateTime.parse("2026-10-11T17:00Z"), "pre", "STATUS_SCHEDULED", 0,
                "15:00", "KC", 0, "LV", 0);
        when(namedJdbc.query(eq("/mlservice/scoreboardByWeek.sql"), params.capture(), any(RowMapper.class)))
                .thenReturn(List.of(game));

        assertThat(repo.findScoreboardByWeek(2026, 5)).containsExactly(game);
        assertThat(params.getValue().getValue("season")).isEqualTo(2026);
        assertThat(params.getValue().getValue("week")).isEqualTo(5);
    }
}
