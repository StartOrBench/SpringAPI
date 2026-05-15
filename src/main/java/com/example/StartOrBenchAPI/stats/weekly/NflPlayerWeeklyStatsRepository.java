package com.example.StartOrBenchAPI.stats.weekly;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflWeeklyStatsLeadersDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public class NflPlayerWeeklyStatsRepository {
    private final JdbcTemplate jdbc;
    private final SqlLoader sqlLoader;

    public NflPlayerWeeklyStatsRepository(JdbcTemplate jdbc, SqlLoader sqlLoader) {
        this.jdbc = jdbc;
        this.sqlLoader = sqlLoader;
    }

    private static final RowMapper<NflWeeklyStatsLeadersDto> WEEKLY_LEADER_MAPPER = (rs, rowNum) ->
           new NflWeeklyStatsLeadersDto(
                   UUID.fromString(rs.getString("player_id")),
                   rs.getString("full_name"),
                   rs.getString("position"),
                   rs.getString("team"),
                   rs.getBigDecimal("fantasy_points"),
                   rs.getBigDecimal("avg_fantasy_points"),
                   rs.getBigDecimal("total_fantasy_points"),
                   rs.getBigDecimal("prev_week_fantasy_points")
           );

    public List<NflWeeklyStatsLeadersDto> topFivePerformers(int week) {
        String sql = sqlLoader.load("/stats/weekly/topFivePerformers.sql");
        return jdbc.query(sql, WEEKLY_LEADER_MAPPER, week, week);
    }
}
