package com.example.StartOrBenchAPI.nflPlayers;

import com.example.StartOrBenchAPI.nflPlayers.dto.NflPlayerDto;
import com.example.StartOrBenchAPI.nflPlayers.dto.NflPlayerSummaryDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Data access for the {@code nfl_players} table.
 */
@Repository
public class NflPlayerRepository {
    private final JdbcTemplate jdbc;

    public NflPlayerRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<NflPlayerSummaryDto> NFL_PLAYER_SUMMARY_MAPPER = (rs, rowNum) ->
            new NflPlayerSummaryDto(
                    UUID.fromString(rs.getString("player_id")),
                    rs.getString("full_name"),
                    rs.getString("position"),
                    rs.getBigDecimal("avg_fantasy_points"),
                    rs.getBigDecimal("prev_week_fantasy_points"),
                    rs.getInt("total_fantasy_points"),
                    rs.getBigDecimal("projected_fantasy_points")
            );

    private static final RowMapper<NflPlayerDto> NFL_PLAYER_MAPPER = (rs, rowNum) ->
            new NflPlayerDto(
                    (UUID) rs.getObject("player_id"),
                    (Integer) rs.getObject("sleeper_id"),
                    rs.getString("team_key"),
                    (Integer) rs.getObject("number"),
                    rs.getString("first_name"),
                    rs.getString("last_name"),
                    rs.getString("full_name"),
                    rs.getString("position"),
                    rs.getString("pos_category"),
                    (Boolean) rs.getObject("active"),
                    rs.getString("status"),
                    rs.getString("height"),
                    (Integer) rs.getObject("weight"),
                    rs.getObject("birthdate", LocalDate.class),
                    (Integer) rs.getObject("experience"),
                    rs.getString("headshot_url")
            );

    /**
     * Returns a list of all active nfl players
     */
    public List<NflPlayerDto> getActivePlayers() {
        return jdbc.query(
                """
                        SELECT *
                        FROM nfl_players
                        WHERE active = true
                        """,
                NFL_PLAYER_MAPPER
        );
    }

    /**
     * Returns active players by position ( all )
     */
    public List<NflPlayerDto> getActiveByPosition(String position) {
        List<NflPlayerDto> results = jdbc.query(
                """
                        SELECT *
                        FROM nfl_players
                        WHERE active = true and position = ?
                        """,
                NFL_PLAYER_MAPPER,
                position
        );
        return results;
    }

    /**
     * Returns active players by position, paginated.
     * Page is zero-indexed. Size is capped at 100.
     */
    public List<NflPlayerDto> getActiveByPosition(int page, int size, String position) {
        if (page < 0) throw new IllegalArgumentException("Page must be >= 0");
        if (size <= 0 || size > 100) throw new IllegalArgumentException("Size must be between 1 and 100");

        int offset = page * size;
        List<NflPlayerDto> results = jdbc.query(
                """
                        SELECT *
                        FROM nfl_players
                        WHERE active = true and position = ?
                        LIMIT ? OFFSET ? 
                        """,
                NFL_PLAYER_MAPPER,
                position,
                size,
                offset
        );
        return results;
    }

    /**
     * Returns the player with the given UUID, or empty if not found.
     */
    public Optional<NflPlayerSummaryDto> findById(UUID playerId) {
        List<NflPlayerSummaryDto> results = jdbc.query(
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
                          WHERE p.player_id = ?
                          GROUP BY p.player_id, p.full_name, p.position, ps.proj_points, pw.fantasy_points
                        """,
                NFL_PLAYER_SUMMARY_MAPPER,
                playerId
        );

        return results.stream().findFirst();
    }

    /**
     * Returns players whose full name exactly matches {@code fullName} (case-insensitive).
     */
    public List<NflPlayerDto> findByName(String fullName) {
        return jdbc.query(
                """
                        SELECT
                          player_id, sleeper_id, team_key, number, first_name, last_name, full_name,
                          position, pos_category, active, status, height, weight, birthdate,
                          experience, headshot_url
                        FROM nfl_players
                        WHERE full_name ILIKE ?
                        """,
                NFL_PLAYER_MAPPER,
                fullName
        );
    }

    /**
     * Returns up to 50 players whose full name contains {@code query} (case-insensitive).
     */
    public List<NflPlayerSummaryDto> searchByName(String query) {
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
                          WHERE p.full_name ILIKE ?
                          GROUP BY p.player_id, p.full_name, p.position, ps.proj_points, pw.fantasy_points
                          ORDER BY p.full_name
                          LIMIT 50
                        """,
                NFL_PLAYER_SUMMARY_MAPPER,
                "%" + query + "%"
        );
    }
}
