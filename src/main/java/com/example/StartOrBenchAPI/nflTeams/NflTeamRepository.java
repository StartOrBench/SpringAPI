package com.example.StartOrBenchAPI.nflTeams;

import com.example.StartOrBenchAPI.nflPlayers.dto.NflPlayerSummaryDto;
import com.example.StartOrBenchAPI.nflPlayers.enums.NflPosition;
import com.example.StartOrBenchAPI.nflTeams.dto.NflTeamDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Data access for the {@code nfl_teams} table.
 */
@Repository
public class NflTeamRepository {
    private final JdbcTemplate jdbc;

    public NflTeamRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<NflTeamDto> NFL_TEAM_MAPPER = (rs, rowNum) ->
            new NflTeamDto(
                    rs.getString("team_key"),
                    (Integer) rs.getObject("team_id"),
                    rs.getString("city"),
                    rs.getString("nickname"),
                    rs.getString("full_name"),
                    rs.getString("conference"),
                    rs.getString("division"),
                    (Integer) rs.getObject("bye_week"),
                    rs.getString("head_coach"),
                    rs.getString("off_coord"),
                    rs.getString("def_coord"),
                    rs.getString("st_coord"),
                    rs.getString("off_scheme"),
                    rs.getString("def_scheme"),
                    rs.getString("color1"),
                    rs.getString("color2"),
                    rs.getString("color3"),
                    rs.getString("color4"),
                    rs.getString("logo_url")
            );

    private static final RowMapper<NflPlayerSummaryDto> NFL_PLAYER_SUMMARY_MAPPER = (rs, rowNum) ->
            new NflPlayerSummaryDto(
                    UUID.fromString(rs.getString("player_id")),
                    rs.getString("full_name"),
                    rs.getString("position"),
                    rs.getBigDecimal("avg_fantasy_points"),
                    rs.getBigDecimal("total_fantasy_points"),
                    rs.getBigDecimal("projected_fantasy_points"),
                    rs.getBigDecimal("prev_week_fantasy_points")
            );

    public Optional<NflTeamDto> findByTeamKey(String teamKey) {
        List<NflTeamDto> results = jdbc.query(
                """
                        SELECT
                          team_key, team_id, city, nickname, full_name,
                          conference, division, bye_week,
                          head_coach, off_coord, def_coord, st_coord,
                          off_scheme, def_scheme,
                          color1, color2, color3, color4,
                          logo_url
                        FROM nfl_teams
                        WHERE team_key = ?
                        """,
                NFL_TEAM_MAPPER,
                teamKey
        );

        return results.stream().findFirst();
    }

    public List<NflPlayerSummaryDto> getNflRosterPositionStatsSummary(String teamKey, NflPosition position) {
        return jdbc.query(
                """
                        WITH current_season AS (
                            SELECT MAX(season) AS season FROM nfl_player_weekly_stats
                        ),
                        prev_week AS (
                            SELECT MAX(week) AS week FROM nfl_player_weekly_stats
                            WHERE season = (SELECT season FROM current_season)
                        ),
                        latest_projection AS (
                            SELECT MAX(week) AS week FROM nfl_player_projected_stats
                            WHERE season = (SELECT season FROM current_season)
                        )
                        SELECT
                            p.player_id,
                            p.full_name,
                            p.position,
                            ROUND(AVG(w.fantasy_points), 2)  AS avg_fantasy_points,
                            ROUND(SUM(w.fantasy_points), 2)  AS total_fantasy_points,
                            ps.proj_points                   AS projected_fantasy_points,
                            pw.fantasy_points                AS prev_week_fantasy_points
                        FROM nfl_players p
                        JOIN nfl_player_weekly_stats w
                            ON p.player_id = w.player_id
                            AND w.season = (SELECT season FROM current_season)
                        LEFT JOIN nfl_player_projected_stats ps
                            ON p.player_id = ps.player_id
                            AND ps.season = (SELECT season FROM current_season)
                            AND ps.week   = (SELECT week FROM latest_projection)
                        LEFT JOIN nfl_player_weekly_stats pw
                            ON p.player_id = pw.player_id
                            AND pw.season = (SELECT season FROM current_season)
                            AND pw.week   = (SELECT week FROM prev_week)
                        WHERE p.team_key = ?
                          AND p.position = ?
                        GROUP BY p.player_id, p.full_name, p.position, ps.proj_points, pw.fantasy_points
                        ORDER BY p.full_name
                        """, NFL_PLAYER_SUMMARY_MAPPER, teamKey, position.toString()
        );
    }

    public List<NflPlayerSummaryDto> getNflRosterStatsSummary(String teamKey) {
        return jdbc.query(
                """
                        WITH current_season AS (
                              SELECT MAX(season) AS season FROM nfl_player_weekly_stats
                          ),
                          prev_week AS (
                              SELECT MAX(week) AS week FROM nfl_player_weekly_stats
                              WHERE season = (SELECT season FROM current_season)
                          ),
                          latest_projection AS (
                              SELECT MAX(week) AS week FROM nfl_player_projected_stats
                              WHERE season = (SELECT season FROM current_season)
                          )
                          SELECT
                              p.player_id,
                              p.full_name,
                              p.position,
                              ROUND(AVG(w.fantasy_points), 2)  AS avg_fantasy_points,
                              ROUND(SUM(w.fantasy_points), 2)  AS total_fantasy_points,
                              ps.proj_points                   AS projected_fantasy_points,
                              pw.fantasy_points                AS prev_week_fantasy_points
                          FROM nfl_players p
                          JOIN nfl_player_weekly_stats w
                              ON p.player_id = w.player_id
                              AND w.season = (SELECT season FROM current_season)
                          LEFT JOIN nfl_player_projected_stats ps
                              ON p.player_id = ps.player_id
                              AND ps.season = (SELECT season FROM current_season)
                              AND ps.week   = (SELECT week FROM latest_projection)
                          LEFT JOIN nfl_player_weekly_stats pw
                              ON p.player_id = pw.player_id
                              AND pw.season = (SELECT season FROM current_season)
                              AND pw.week   = (SELECT week FROM prev_week)
                          WHERE p.team_key = ?
                          GROUP BY p.player_id, p.full_name, p.position, ps.proj_points, pw.fantasy_points
                          ORDER BY p.position, p.full_name
                        """, NFL_PLAYER_SUMMARY_MAPPER, teamKey
        );
    }

}
