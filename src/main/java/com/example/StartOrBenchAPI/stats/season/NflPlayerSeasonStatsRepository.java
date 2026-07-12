package com.example.StartOrBenchAPI.stats.season;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.stats.season.dto.NflPlayerSeasonStatsDto;
import com.example.StartOrBenchAPI.stats.season.dto.NflPlayerSimplifiedStatsDto;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Data access for NFL player season stats. */
@Repository
public class NflPlayerSeasonStatsRepository {
    private final JdbcTemplate jdbc;
    private final SqlLoader sqlLoader;

    public NflPlayerSeasonStatsRepository(JdbcTemplate jdbc, SqlLoader sqlLoader) {
        this.jdbc = jdbc;
        this.sqlLoader = sqlLoader;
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
