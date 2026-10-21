package com.example.StartOrBenchAPI.stats.weekly;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.stats.StatsFixtures;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflTeamWeeklyStatsDto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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
class NflTeamWeeklyStatsRepositoryTest {

    @Mock private NamedParameterJdbcTemplate namedJdbc;
    @Mock private SqlLoader sqlLoader;
    @InjectMocks private NflTeamWeeklyStatsRepository repo;

    private static final UUID TEAM_ID = UUID.fromString("00000000-0000-0000-0000-0000000000aa");

    @Test
    void upsertBatch_loadsTheUpsertSqlBatchesEveryRowAndSumsCounts() {
        when(sqlLoader.load("/upserts/nfl_team_weekly_stats.sql")).thenReturn("UPSERT");
        when(namedJdbc.batchUpdate(eq("UPSERT"), any(SqlParameterSource[].class))).thenReturn(new int[]{1});

        int written = repo.upsertBatch(List.of(StatsFixtures.record(NflTeamWeeklyStatsDto.class, Map.of("teamId", TEAM_ID, "season", 2025, "week", 1, "passingYards", 250))));

        assertThat(written).isEqualTo(1);
        ArgumentCaptor<SqlParameterSource[]> batch = ArgumentCaptor.forClass(SqlParameterSource[].class);
        verify(namedJdbc).batchUpdate(eq("UPSERT"), batch.capture());
        assertThat(batch.getValue()[0].getValue("teamId")).isEqualTo(TEAM_ID);
        assertThat(batch.getValue()[0].getValue("passingYards")).isEqualTo(250);
        assertThat(batch.getValue()[0].getValue("fgMade60Plus")).isNull();
    }
}
