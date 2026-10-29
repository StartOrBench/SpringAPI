package com.example.StartOrBenchAPI.stats.weekly;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerLivePointsDto;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerPointsTrendDto;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerWeeklyLiveStatsDto;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerWeeklyStatsDto;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflWeeklyStatsSimplifiedDto;
import com.example.StartOrBenchAPI.stats.weekly.dto.RecentWeeklyStatsDto;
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

/** Data access for NFL player weekly stats. */
@Repository
public class NflPlayerWeeklyStatsRepository {
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate namedJdbc;
    private final SqlLoader sqlLoader;

    public NflPlayerWeeklyStatsRepository(JdbcTemplate jdbc, NamedParameterJdbcTemplate namedJdbc, SqlLoader sqlLoader) {
        this.jdbc = jdbc;
        this.namedJdbc = namedJdbc;
        this.sqlLoader = sqlLoader;
    }

    /** Upserts full weekly rows (one statement per row); returns the number of rows written. */
    public int upsertBatch(List<NflPlayerWeeklyStatsDto> rows) {
        String sql = sqlLoader.load("/upserts/nfl_player_weekly_stats.sql");
        SqlParameterSource[] batch = rows.stream().map(SimplePropertySqlParameterSource::new).toArray(SqlParameterSource[]::new);
        return Arrays.stream(namedJdbc.batchUpdate(sql, batch)).sum();
    }

    /** Upserts live box-score rows; only the live columns change on an existing row. Returns rows written. */
    public int upsertLiveBatch(List<NflPlayerWeeklyLiveStatsDto> rows) {
        String sql = sqlLoader.load("/upserts/nfl_player_weekly_stats_live.sql");
        SqlParameterSource[] batch = rows.stream().map(SimplePropertySqlParameterSource::new).toArray(SqlParameterSource[]::new);
        return Arrays.stream(namedJdbc.batchUpdate(sql, batch)).sum();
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

    /**
     * Returns every REG weekly row of the season with week in [fromWeek, toWeek], joined to nfl_player_info for
     * position and name, ordered by week then player. A null position means all positions; otherwise the match is
     * case-insensitive.
     */
    public List<RecentWeeklyStatsDto> getRecentPlayerWeeklyStats(int season, int fromWeek, int toWeek, String position) {
        String sql = sqlLoader.load("/stats/weekly/recentPlayerWeeklyStats.sql");
        return jdbc.query(sql, RecentWeeklyStatsDto.ROW_MAPPER, season, fromWeek, toWeek, position, position);
    }

    /**
     * Returns {playerId, fantasyPointsPpr} for every player with a row in the given season/week
     * (REG season only) — a lightweight projection for the live ticker's point sum, rather than the
     * full stat line from getAllPlayerWeeklyStats.
     */
    public List<NflPlayerLivePointsDto> getLivePoints(int season, int week) {
        String sql = sqlLoader.load("/stats/weekly/livePoints.sql");
        return jdbc.query(sql, NflPlayerLivePointsDto.ROW_MAPPER, season, week);
    }

    /**
     * Returns the highest fantasy scorers at a position for the given season/week (REG only),
     * best first. Throws IllegalArgumentException if page or size are out of range.
     */
    public List<NflWeeklyStatsSimplifiedDto> getPlayerWeeklyStatsByPosition(int season, int week, String position, int page, int size) {
        if (page < 0) throw new IllegalArgumentException("Page must be >= 0");
        if (size <= 0 || size > 100) throw new IllegalArgumentException("Size must be between 1 and 100");

        int offset = page * size;
        String sql = sqlLoader.load("/stats/weekly/playerStatsByPosition.sql");
        return jdbc.query(sql, NflWeeklyStatsSimplifiedDto.ROW_MAPPER, season, season, week, position, size, offset);
    }
}
