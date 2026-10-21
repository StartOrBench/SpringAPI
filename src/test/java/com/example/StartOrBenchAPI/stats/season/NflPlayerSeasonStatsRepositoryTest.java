package com.example.StartOrBenchAPI.stats.season;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.stats.StatsFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NflPlayerSeasonStatsRepositoryTest {

    @Mock private JdbcTemplate jdbc;
    @Mock private NamedParameterJdbcTemplate namedJdbc;
    @Mock private SqlLoader sqlLoader;

    private NflPlayerSeasonStatsRepository repo;

    private static final UUID PLAYER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @BeforeEach
    void setUp() {
        repo = new NflPlayerSeasonStatsRepository(jdbc, namedJdbc, sqlLoader);
    }

    @Test
    void upsertBatch_loadsTheUpsertSqlBatchesEveryRowAndSumsCounts() {
        when(sqlLoader.load("/upserts/nfl_player_seasonal_stats.sql")).thenReturn("UPSERT");
        when(namedJdbc.batchUpdate(eq("UPSERT"), any(SqlParameterSource[].class))).thenReturn(new int[]{1, 1});

        int written = repo.upsertBatch(List.of(
                StatsFixtures.season(PLAYER_ID, 2025, Map.of("games", 17)),
                StatsFixtures.season(PLAYER_ID, 2026, Map.of())));

        assertThat(written).isEqualTo(2);
        ArgumentCaptor<SqlParameterSource[]> batch = ArgumentCaptor.forClass(SqlParameterSource[].class);
        verify(namedJdbc).batchUpdate(eq("UPSERT"), batch.capture());
        assertThat(batch.getValue()).hasSize(2);
        assertThat(batch.getValue()[0].getValue("games")).isEqualTo(17);
        assertThat(batch.getValue()[1].getValue("games")).isNull();
    }
}
