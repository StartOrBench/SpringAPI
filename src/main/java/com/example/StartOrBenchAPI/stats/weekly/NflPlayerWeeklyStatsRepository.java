package com.example.StartOrBenchAPI.stats.weekly;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerPointsTrendDto;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerWeeklyStatsDto;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflWeeklyStatsSimplifiedDto;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Data access for NFL player weekly stats. */
@Repository
public class NflPlayerWeeklyStatsRepository {
    private final JdbcTemplate jdbc;
    private final SqlLoader sqlLoader;

    public NflPlayerWeeklyStatsRepository(JdbcTemplate jdbc, SqlLoader sqlLoader) {
        this.jdbc = jdbc;
        this.sqlLoader = sqlLoader;
    }

    /** Returns the top 5 fantasy point scorers for the given week in the 2024 regular season. */
    public List<NflWeeklyStatsSimplifiedDto> topFivePerformers(int week) {
        String sql = sqlLoader.load("/stats/weekly/topFivePerformers.sql");
        return jdbc.query(sql, NflWeeklyStatsSimplifiedDto.ROW_MAPPER, week, week);
    }

    /** Returns simplified weekly stats for a player (by Sleeper ID) in the given week, or empty if not found. */
    public Optional<NflWeeklyStatsSimplifiedDto> getPlayerWeeklyStats(int week, UUID playerId) {
        String sql = sqlLoader.load("/stats/weekly/simplifiedPlayerWeeklyStats.sql");
        try {
            return Optional.ofNullable(jdbc.queryForObject(sql, NflWeeklyStatsSimplifiedDto.ROW_MAPPER, week, playerId));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    /**
     * Returns every regular-season week of fantasy scoring for a player, oldest week
     * first, from the latest season in which they have at least two scored weeks. The
     * id is bound twice — the query picks the season from the player's own rows before
     * selecting them.
     */
    public List<NflPlayerPointsTrendDto> getPlayerPointsTrend(UUID playerId) {
        String sql = sqlLoader.load("/stats/weekly/playerPointsTrend.sql");
        return jdbc.query(sql, NflPlayerPointsTrendDto.ROW_MAPPER, playerId, playerId);
    }

    /** Returns full weekly stats for a player (by Sleeper ID) in the given week, or empty if not found. */
    public Optional<NflPlayerWeeklyStatsDto> getPlayerFullWeeklyStats(int week, UUID playerId) {
        String sql = sqlLoader.load("/stats/weekly/playerWeeklyStats.sql");
        try {
            return Optional.ofNullable(jdbc.queryForObject(sql, NflPlayerWeeklyStatsDto.ROW_MAPPER, week, playerId));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    /** Returns full weekly stats for every player in the given season/week (REG season only). */
    public List<NflPlayerWeeklyStatsDto> getAllPlayerWeeklyStats(int season, int week) {
        String sql = sqlLoader.load("/stats/weekly/allPlayerWeeklyStats.sql");
        return jdbc.query(sql, NflPlayerWeeklyStatsDto.ROW_MAPPER, season, week);
    }
}
