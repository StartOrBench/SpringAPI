package com.example.StartOrBenchAPI.stats.weekly;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflTeamWeeklyStatsDto;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SimplePropertySqlParameterSource;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;

import java.util.Arrays;
import java.util.List;

/** Data access for NFL weekly team stats. */
@Repository
public class NflTeamWeeklyStatsRepository {
    private final NamedParameterJdbcTemplate namedJdbc;
    private final SqlLoader sqlLoader;

    public NflTeamWeeklyStatsRepository(NamedParameterJdbcTemplate namedJdbc, SqlLoader sqlLoader) {
        this.namedJdbc = namedJdbc;
        this.sqlLoader = sqlLoader;
    }

    /** Upserts full weekly team rows (one statement per row); returns the number of rows written. */
    public int upsertBatch(List<NflTeamWeeklyStatsDto> rows) {
        String sql = sqlLoader.load("/upserts/nfl_team_weekly_stats.sql");
        SqlParameterSource[] batch = rows.stream().map(SimplePropertySqlParameterSource::new).toArray(SqlParameterSource[]::new);
        return Arrays.stream(namedJdbc.batchUpdate(sql, batch)).sum();
    }
}
