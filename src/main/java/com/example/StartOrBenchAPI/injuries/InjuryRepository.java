package com.example.StartOrBenchAPI.injuries;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.injuries.dto.InjuryDto;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;

import java.util.Arrays;
import java.util.List;

@Repository
public class InjuryRepository {
    private final NamedParameterJdbcTemplate namedJdbc;
    private final SqlLoader sqlLoader;

    public InjuryRepository(NamedParameterJdbcTemplate namedJdbc, SqlLoader sqlLoader)
    {
        this.namedJdbc = namedJdbc;
        this.sqlLoader = sqlLoader;
    }

    /** Upserts by injury_id; returns rows actually written, so an unchanged rerun returns 0. */
    public int upsertInjuries(List<InjuryDto> injuries) {
        String sql = sqlLoader.load("/upserts/nfl_player_injuries.sql");
        SqlParameterSource[] batch = injuries.stream().map(
                        i -> new MapSqlParameterSource()
                                .addValue("injuryId", i.injuryId())
                                .addValue("playerId", i.playerId())
                                .addValue("status", i.status())
                                .addValue("shortNews", i.shortNews())
                                .addValue("longNews", i.longNews())
                                .addValue("source", i.source()))
                .toArray(SqlParameterSource[]::new);
        return Arrays.stream(namedJdbc.batchUpdate(sql, batch)).sum();
    }
}
