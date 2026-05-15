package com.example.StartOrBenchAPI.stats.weekly;

import com.example.StartOrBenchAPI.stats.weekly.dto.NflWeeklyStatsLeadersDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public class NflPlayerWeeklyStatsRepository {
    private final JdbcTemplate jdbc;

    public NflPlayerWeeklyStatsRepository(JdbcTemplate jdbc){
        this.jdbc = jdbc;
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

    // top 5 performers for a week
    public List<NflWeeklyStatsLeadersDto> topFivePerformers(int week) {
        List<NflWeeklyStatsLeadersDto> results = jdbc.query(
                """
                     WITH season_stats AS (
                           SELECT
                               player_id,
                               ROUND(AVG(fantasy_points), 2) AS avg_fantasy_points,
                               ROUND(SUM(fantasy_points), 2) AS total_fantasy_points
                           FROM nfl_player_weekly_stats
                           WHERE season = 2024
                             AND season_type = 'REG'
                           GROUP BY player_id
                       ),
                       prev_week_stats AS (
                           SELECT player_id, fantasy_points AS prev_week_fantasy_points
                           FROM nfl_player_weekly_stats
                           WHERE season = 2024
                             AND week   = ? - 1
                             AND season_type = 'REG'
                       )
                       SELECT
                           p.player_id,
                           p.full_name,
                           p.position,
                           t.full_name                          AS team,
                           w.fantasy_points,
                           ss.avg_fantasy_points,
                           ss.total_fantasy_points,
                           pw.prev_week_fantasy_points
                       FROM nfl_player_weekly_stats w
                       JOIN nfl_players p        ON w.player_id = p.player_id
                       JOIN nfl_teams t          ON p.team_key  = t.team_key
                       LEFT JOIN season_stats ss    ON w.player_id = ss.player_id
                       LEFT JOIN prev_week_stats pw ON w.player_id = pw.player_id
                       WHERE w.season      = 2024
                         AND w.week        = ?
                         AND w.season_type = 'REG'
                       ORDER BY w.fantasy_points DESC
                       LIMIT 5
                    """,
                WEEKLY_LEADER_MAPPER,
                week, week
        );

        return results;
    }
}