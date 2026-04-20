package com.example.StartOrBenchAPI.stats.weekly;

import com.example.StartOrBenchAPI.stats.weekly.dto.NflWeeklyStatsLeadersDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public class NflPlayerWeeklyStatsRepo {
    private final JdbcTemplate jdbc;

    public NflPlayerWeeklyStatsRepo(JdbcTemplate jdbc){
        this.jdbc = jdbc;
    }

    private static final RowMapper<NflWeeklyStatsLeadersDto> WEEKLY_LEADER_MAPPER = (rs, rowNum) ->
           new NflWeeklyStatsLeadersDto(
                   rs.getString("full_name"),
                   rs.getString("position"),
                   rs.getString("team"),
                   (BigDecimal) rs.getObject("fantasy_points_ppr")
           );

    // top 5 performers for a week
    public List<NflWeeklyStatsLeadersDto> topFivePerformers(int week) {
        List<NflWeeklyStatsLeadersDto> results = jdbc.query(
                """
                        SELECT
                            p.full_name,
                            p.position,
                            t.full_name       AS team,
                            w.fantasy_points_ppr
                        FROM nfl_player_weekly_stats w
                        JOIN nfl_players p ON w.player_id = p.player_id
                        JOIN nfl_teams t   ON p.team_key  = t.team_key
                        WHERE w.season      = 2024
                          AND w.week        = ?
                          AND w.season_type = 'REG'
                        ORDER BY w.fantasy_points_ppr DESC
                        LIMIT 5;
                    """,
                WEEKLY_LEADER_MAPPER,
                week
        );

        return results;
    }
}