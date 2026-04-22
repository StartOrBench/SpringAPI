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
                    rs.getObject("updated_at", java.time.OffsetDateTime.class),
                    rs.getString("team_abbr")
            );

    public Optional<FantasyRosterDto> findById(int id) {
        List<FantasyRosterDto> results = jdbc.query(
                """
                        SELECT r.id, r.roster_id, r.player_id, r.def_id, r.is_starter,
                               r.created_at, r.updated_at, d.team_abbr
                        FROM user_teams_rosters r
                        LEFT JOIN nfl_defenses d ON r.def_id = d.def_id
                        WHERE r.id = ?
                        """,
                ROSTER_MAPPER,
                id
        );
        return results.stream().findFirst();
    }

    public List<FantasyRosterDto> findByRosterId(UUID rosterId) {
        return jdbc.query(
                """
                        SELECT r.id, r.roster_id, r.player_id, r.def_id, r.is_starter,
                               r.created_at, r.updated_at, d.team_abbr
                        FROM user_teams_rosters r
                        LEFT JOIN nfl_defenses d ON r.def_id = d.def_id
                        WHERE r.roster_id = ?
                        ORDER BY r.id
                        """,
                ROSTER_MAPPER,
                rosterId
        );
    }

    public List<FantasyRosterDto> findByUserId(UUID userId) {
        return jdbc.query(
                """
                        
                                    SELECT r.id, r.roster_id, r.player_id, r.def_id, r.is_starter,
                                           r.created_at, r.updated_at, d.team_abbr
                                    FROM fantasy_team_info t
                                    JOIN fantasy_rosters r ON r.roster_id = t.user_team_id
                                    LEFT JOIN nfl_defenses d ON r.def_id = d.def_id
                                    WHERE t.user_id = ?
                                    ORDER BY r.id;
                        """,
                ROSTER_MAPPER,
                userId
        );
    }
}
