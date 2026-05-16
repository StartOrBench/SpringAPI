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

@Repository
public class NflPlayerSeasonStatsRepository {
    private final JdbcTemplate jdbc;
    private final SqlLoader sqlLoader;

    public NflPlayerSeasonStatsRepository(JdbcTemplate jdbc, SqlLoader sqlLoader) {
        this.jdbc = jdbc;
        this.sqlLoader = sqlLoader;
    }
    public Optional<NflPlayerSimplifiedStatsDto> getPlayerSimplifiedSeasonStats(UUID playerId, int seasonId) {
        String sql = sqlLoader.load("/stats/season/playerSeasonStatsSimplified.sql");
        try {
            return Optional.ofNullable(jdbc.queryForObject(sql, NflPlayerSimplifiedStatsDto.ROW_MAPPER, seasonId, playerId));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }

    }
    public Optional<NflPlayerSeasonStatsDto> getPlayerSeasonStats(UUID playerId, int seasonId) {
        String sql = sqlLoader.load("/stats/season/playerSeasonStats.sql");
        try {
            return Optional.ofNullable(jdbc.queryForObject(sql, NflPlayerSeasonStatsDto.ROW_MAPPER, seasonId, playerId));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }

    }

    public Optional<List<NflPlayerSimplifiedStatsDto>> getNflTeamPlayersSimplifiedSeasonStats(int nflTeamId, int season) {

        String sql = sqlLoader.load("/stats/season/nflTeamPlayersSeasonStatsSimplified.sql");
        try {
            return Optional.of(jdbc.query(sql, NflPlayerSimplifiedStatsDto.ROW_MAPPER, nflTeamId, season));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }

    }

    public Optional<List<NflPlayerSeasonStatsDto>> getNflTeamPlayersSeasonStats(int nflTeamId, int season) {

        String sql = sqlLoader.load("/stats/season/playerSeasonStatsSimplified.sql");
        try {
            return Optional.of(jdbc.query(sql, NflPlayerSeasonStatsDto.ROW_MAPPER, nflTeamId, season));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }

    }

}
