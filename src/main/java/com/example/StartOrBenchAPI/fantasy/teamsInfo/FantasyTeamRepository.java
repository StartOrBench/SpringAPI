package com.example.StartOrBenchAPI.fantasy.teamsInfo;

import com.example.StartOrBenchAPI.fantasy.teamsInfo.dto.FantasyTeamInfoDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class FantasyTeamRepository {
    private final JdbcTemplate jdbc;

    public FantasyTeamRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<FantasyTeamInfoDto> TEAM_MAPPER = (rs, rowNum) ->
            new FantasyTeamInfoDto(
                    (UUID) rs.getObject("user_team_id"),
                    (UUID) rs.getObject("sob_user_id"),
                    rs.getLong("league_id"),
                    rs.getInt("tot_points"),
                    rs.getInt("wins"),
                    rs.getInt("losses"),
                    rs.getString("team_name"),
                    rs.getString("owner_name"),
                    rs.getTimestamp("created_at"),
                    rs.getTimestamp("updated_at")
            );

    public Optional<FantasyTeamInfoDto> findById(UUID userTeamId) {
        List<FantasyTeamInfoDto> results = jdbc.query(
                """
                SELECT user_team_id, sob_user_id, league_id, tot_points, wins, losses,
                       team_name, owner_name, created_at, updated_at
                FROM sob_user_teams
                WHERE user_team_id = ?
                """,
                TEAM_MAPPER,
                userTeamId
        );
        return results.stream().findFirst();
    }

    public List<FantasyTeamInfoDto> findByUserId(UUID userId) {
        return jdbc.query(
                """
                SELECT user_team_id, sob_user_id, league_id, tot_points, wins, losses,
                       team_name, owner_name, created_at, updated_at
                FROM sob_user_teams
                WHERE sob_user_id = ?
                ORDER BY created_at
                """,
                TEAM_MAPPER,
                userId
        );
    }
}
