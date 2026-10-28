package com.example.StartOrBenchAPI.stats.season;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.stats.season.dto.NflPlayerSeasonStatsDto;
import com.example.StartOrBenchAPI.stats.season.dto.NflPlayerSimplifiedStatsDto;
import com.example.StartOrBenchAPI.stats.season.dto.SeasonFantasySummaryDto;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SimplePropertySqlParameterSource;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Data access for NFL player season stats. */
@Repository
public class NflPlayerSeasonStatsRepository {
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate namedJdbc;
    private final SqlLoader sqlLoader;

    public NflPlayerSeasonStatsRepository(JdbcTemplate jdbc, NamedParameterJdbcTemplate namedJdbc, SqlLoader sqlLoader) {
        this.jdbc = jdbc;
        this.namedJdbc = namedJdbc;
        this.sqlLoader = sqlLoader;
    }

    /** Upserts full season rows (one statement per row); returns the number of rows written. */
    public int upsertBatch(List<NflPlayerSeasonStatsDto> rows) {
        String sql = sqlLoader.load("/upserts/nfl_player_seasonal_stats.sql");
        SqlParameterSource[] batch = rows.stream().map(SimplePropertySqlParameterSource::new).toArray(SqlParameterSource[]::new);
        return Arrays.stream(namedJdbc.batchUpdate(sql, batch)).sum();
    }

    /** Every fantasy-position player's and defense's current regular-season fantasy line. */
    public List<SeasonFantasySummaryDto> seasonFantasySummaries() {
        return jdbc.query(sqlLoader.load("/stats/season/seasonFantasySummaries.sql"), SeasonFantasySummaryDto.ROW_MAPPER);
    }

    /** Returns simplified season stats for a player in the given season, or empty if not found. */
    public Optional<NflPlayerSimplifiedStatsDto> getPlayerSimplifiedSeasonStats(UUID playerId, int seasonId) {
        String sql = sqlLoader.load("/stats/season/playerSeasonStatsSimplified.sql");
        try {
            return Optional.ofNullable(jdbc.queryForObject(sql, NflPlayerSimplifiedStatsDto.ROW_MAPPER, seasonId, playerId));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }

    }
    /** Returns full season stats for a player in the given season, or empty if not found. */
    public Optional<NflPlayerSeasonStatsDto> getPlayerSeasonStats(UUID playerId, int seasonId) {
        String sql = sqlLoader.load("/stats/season/playerSeasonStats.sql");
        try {
            return Optional.ofNullable(jdbc.queryForObject(sql, NflPlayerSeasonStatsDto.ROW_MAPPER, seasonId, playerId));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }

    }

    /** Returns simplified season stats for all players on the given team in the given season. */
    public Optional<List<NflPlayerSimplifiedStatsDto>> getNflTeamPlayersSimplifiedSeasonStats(UUID nflTeamId, int season) {

        String sql = sqlLoader.load("/stats/season/nflTeamPlayersSeasonStatsSimplified.sql");
        try {
            return Optional.of(jdbc.query(sql, NflPlayerSimplifiedStatsDto.ROW_MAPPER, nflTeamId, season));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }

    }

    /** Returns full season stats for all players on the given team in the given season. */
    public Optional<List<NflPlayerSeasonStatsDto>> getNflTeamPlayersSeasonStats(UUID nflTeamId, int season) {

        String sql = sqlLoader.load("/stats/season/nflTeamPlayersSeasonStats.sql");
        try {
            return Optional.of(jdbc.query(sql, NflPlayerSeasonStatsDto.ROW_MAPPER, nflTeamId, season));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }

    }

}
