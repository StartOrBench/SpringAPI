package com.example.StartOrBenchAPI.sobUserTeams;

import com.example.StartOrBenchAPI.sobUserTeams.dto.SobUserTeam;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class SobUserTeamRepository {
    private final JdbcTemplate jdbc;

    public SobUserTeamRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<SobUserTeam> SOB_USER_TEAM_MAPPER = (rs, rowNum) ->
            new SobUserTeam(
                    (UUID) rs.getObject("user_team_id"),
                    (UUID) rs.getObject("sob_user_id"),
                    rs.getLong("league_id"),
                    rs.getObject("created_at", java.time.OffsetDateTime.class),
                    rs.getObject("updated_at", java.time.OffsetDateTime.class)
            );

    /** Returns the team with the given UUID, or empty if not found. */
    public Optional<SobUserTeam> findById(UUID userTeamId) {
        List<SobUserTeam> results = jdbc.query(
                """
                SELECT user_team_id, sob_user_id, league_id, created_at, updated_at
                FROM sob_user_teams
                WHERE user_team_id = ?
                """,
                SOB_USER_TEAM_MAPPER,
                userTeamId
        );
        return results.stream().findFirst();
    }

    /** Returns all teams belonging to the given user. */
    public List<SobUserTeam> findByUserId(UUID sobUserId) {
        return jdbc.query(
                """
                SELECT user_team_id, sob_user_id, league_id, created_at, updated_at
                FROM sob_user_teams
                WHERE sob_user_id = ?
                ORDER BY created_at
                """,
                SOB_USER_TEAM_MAPPER,
                sobUserId
        );
    }
}
