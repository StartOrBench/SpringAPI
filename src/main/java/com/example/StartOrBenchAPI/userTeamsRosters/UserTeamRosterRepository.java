package com.example.StartOrBenchAPI.userTeamsRosters;

import com.example.StartOrBenchAPI.userTeamsRosters.dto.UserTeamRoster;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class UserTeamRosterRepository {
    private final JdbcTemplate jdbc;

    public UserTeamRosterRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<UserTeamRoster> USER_TEAM_ROSTER_MAPPER = (rs, rowNum) ->
            new UserTeamRoster(
                    rs.getInt("id"),
                    (UUID) rs.getObject("roster_id"),
                    (UUID) rs.getObject("player_id"),
                    (UUID) rs.getObject("def_id"),
                    rs.getObject("created_at", java.time.OffsetDateTime.class),
                    rs.getObject("updated_at", java.time.OffsetDateTime.class)
            );

    /** Returns the roster entry with the given id, or empty if not found. */
    public Optional<UserTeamRoster> findById(int id) {
        List<UserTeamRoster> results = jdbc.query(
                """
                SELECT id, roster_id, player_id, def_id, created_at, updated_at
                FROM user_teams_rosters
                WHERE id = ?
                """,
                USER_TEAM_ROSTER_MAPPER,
                id
        );
        return results.stream().findFirst();
    }

    /** Returns all roster entries for the given team (roster_id). */
    public List<UserTeamRoster> findByRosterId(UUID rosterId) {
        return jdbc.query(
                """
                SELECT id, roster_id, player_id, def_id, created_at, updated_at
                FROM user_teams_rosters
                WHERE roster_id = ?
                ORDER BY id
                """,
                USER_TEAM_ROSTER_MAPPER,
                rosterId
        );
    }

    /** Returns all roster entries for every team belonging to the given user. */
    public List<UserTeamRoster> findByUserId(UUID sobUserId) {
        return jdbc.query(
                """
                SELECT utr.id, utr.roster_id, utr.player_id, utr.def_id, utr.created_at, utr.updated_at
                FROM user_teams_rosters utr
                JOIN sob_user_teams sut ON sut.user_team_id = utr.roster_id
                WHERE sut.sob_user_id = ?
                ORDER BY utr.roster_id, utr.id
                """,
                USER_TEAM_ROSTER_MAPPER,
                sobUserId
        );
    }
}
