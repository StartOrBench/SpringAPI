package com.example.StartOrBenchAPI.stats.weekly;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerWeeklyStatsDto;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflWeeklyStatsSimplifiedDto;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class NflPlayerWeeklyStatsRepository {
    private final JdbcTemplate jdbc;
    private final SqlLoader sqlLoader;

    public NflPlayerWeeklyStatsRepository(JdbcTemplate jdbc, SqlLoader sqlLoader) {
        this.jdbc = jdbc;
        this.sqlLoader = sqlLoader;
    }

    public List<NflWeeklyStatsSimplifiedDto> topFivePerformers(int week) {
        String sql = sqlLoader.load("/stats/weekly/topFivePerformers.sql");
        return jdbc.query(sql, NflWeeklyStatsSimplifiedDto.ROW_MAPPER, week, week);
    }

    public Optional<NflWeeklyStatsSimplifiedDto> getPlayerWeeklyStats(int week, int playerId) {
        String sql = sqlLoader.load("/stats/weekly/simplifiedPlayerWeeklyStats.sql");
        try {
            return Optional.ofNullable(jdbc.queryForObject(sql, NflWeeklyStatsSimplifiedDto.ROW_MAPPER, week, playerId));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    public Optional<NflPlayerWeeklyStatsDto> getPlayerFullWeeklyStats(int week, int playerId) {
        String sql = sqlLoader.load("/stats/weekly/playerWeeklyStats.sql");
        try {
            return Optional.ofNullable(jdbc.queryForObject(sql, NflPlayerWeeklyStatsDto.ROW_MAPPER, week, playerId));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }
}
