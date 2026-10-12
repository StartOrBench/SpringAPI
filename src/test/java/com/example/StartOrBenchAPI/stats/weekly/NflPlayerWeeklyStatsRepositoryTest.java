package com.example.StartOrBenchAPI.stats.weekly;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerWeeklyStatsDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
import java.util.List;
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
    @Mock private SqlLoader sqlLoader;

    private NflPlayerWeeklyStatsRepository repo;

    private static final UUID PLAYER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @BeforeEach
    void setUp() {
        lenient().when(sqlLoader.load(anyString())).thenReturn("");
        repo = new NflPlayerWeeklyStatsRepository(jdbc, sqlLoader);
    }

    private NflPlayerWeeklyStatsDto sampleStats(int season, int week) {
        return new NflPlayerWeeklyStatsDto(
                PLAYER_ID, "KC", season, week, "REG", "BUF",
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, null, 0, null, null,
                0, 0, 0, 0, 0, 0, null, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, null, 0, null, null, null, null,
                0, new BigDecimal("18.4"), new BigDecimal("24.4")
        );
    }

    @Test
    void getAllPlayerWeeklyStats_returnsAllPlayersForSeasonAndWeek() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(2026), eq(5)))
                .thenReturn(List.of(sampleStats(2026, 5)));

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
}
