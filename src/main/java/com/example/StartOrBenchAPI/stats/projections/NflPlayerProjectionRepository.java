package com.example.StartOrBenchAPI.stats.projections;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.stats.projections.dto.PlayerProjectionUpsertDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;

import java.util.List;

/** Data access for NFL player projected-vs-actual fantasy points (model predictions + eval). */
@Repository
public class NflPlayerProjectionRepository {
    private final SqlLoader sqlLoader;
    private final NamedParameterJdbcTemplate namedJdbc;

    public NflPlayerProjectionRepository(JdbcTemplate jdbc, SqlLoader sqlLoader) {
        this.sqlLoader = sqlLoader;
        this.namedJdbc = new NamedParameterJdbcTemplate(jdbc);
    }

    /** Returns number of nfl_player_projected_stats rows upserted. */
    public int upsertBatch(List<PlayerProjectionUpsertDto> rows) {
        String sql = sqlLoader.load("/upserts/nfl_player_projections.sql");
        SqlParameterSource[] batch = rows.stream().map(
                r -> new MapSqlParameterSource()
                        .addValue("playerId", r.playerId())
                        .addValue("season", r.season())
                        .addValue("week", r.week())
                        .addValue("projPoints", r.projPoints())
                        .addValue("actualPoints", r.actualPoints()))
                .toArray(SqlParameterSource[]::new);
        return namedJdbc.batchUpdate(sql, batch).length;
    }
}
