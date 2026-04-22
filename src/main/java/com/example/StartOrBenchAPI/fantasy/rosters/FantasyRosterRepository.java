package com.example.StartOrBenchAPI.fantasy.rosters;

import com.example.StartOrBenchAPI.fantasy.rosters.dto.FantasyRosterDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class FantasyRosterRepository {
    private final JdbcTemplate jdbc;

    public FantasyRosterRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<FantasyRosterDto> ROSTER_MAPPER = (rs, rowNum) ->
            new FantasyRosterDto(
                    rs.getInt("id"),
                    (UUID) rs.getObject("roster_id"),
                    (UUID) rs.getObject("player_id"),
                    (UUID) rs.getObject("def_id"),
                    rs.getBoolean("is_starter"),
                    rs.getObject("created_at", java.time.OffsetDateTime.class),
                    rs.getObject("updated_at", java.time.OffsetDateTime.class)
            );

    public Optional<FantasyRosterDto> findById(int id) {
        List<FantasyRosterDto> results = jdbc.query(
                """
                SELECT id, roster_id, player_id, def_id, is_starter, created_at, updated_at
                FROM user_teams_rosters
                WHERE id = ?
                """,
                ROSTER_MAPPER,
                id
        );
        return results.stream().findFirst();
    }

    public List<FantasyRosterDto> findByRosterId(UUID rosterId) {
        return jdbc.query(
                """
                SELECT user_id, roster_id, player_id, def_id, is_starter, created_at, updated_at
                FROM user_teams_rosters
                WHERE roster_id = ?
                ORDER BY id
                """,
                ROSTER_MAPPER,
                rosterId
        );
    }

    public List<FantasyRosterDto> findByUserId(UUID userId) {
        return jdbc.query(
                """
                                       
                                          
                                    SELECT
                                          r.id,
                                          r.roster_id,
                                          r.player_id,
                                          r.def_id,
                                          r.is_starter,
                                          r.created_at,
                                          r.updated_at
                                      FROM fantasy_team_info t
                                      JOIN fantasy_rosters r ON r.roster_id = t.user_team_id
                                      WHERE t.user_id = ?;
                """,
                ROSTER_MAPPER,
                userId
        );
    }
}
