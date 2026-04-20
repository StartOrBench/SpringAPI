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
                SELECT id, roster_id, player_id, def_id, is_starter, created_at, updated_at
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
                SELECT utr.id, utr.roster_id, utr.player_id, utr.def_id, utr.is_starter,
                       utr.created_at, utr.updated_at
                FROM user_teams_rosters utr
                JOIN sob_user_teams sut ON sut.user_team_id = utr.roster_id
                WHERE sut.sob_user_id = ?
                ORDER BY utr.roster_id, utr.id
                """,
                ROSTER_MAPPER,
                userId
        );
    }
}
