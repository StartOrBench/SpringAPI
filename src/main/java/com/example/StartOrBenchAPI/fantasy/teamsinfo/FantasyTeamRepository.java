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
                    (UUID) rs.getObject("user_id"),
                    rs.getLong("league_id"),
                    rs.getInt("tot_points"),
                    rs.getInt("wins"),
                    rs.getInt("losses"),
                    rs.getString("team_name"),
                    rs.getString("owner_name")

            );

    public Optional<FantasyTeamInfoDto> findById(UUID userTeamId) {
        List<FantasyTeamInfoDto> results = jdbc.query(
                """
                SELECT user_team_id, user_id, league_id, tot_points, wins, losses,
                       team_name, owner_name
                FROM fantasy_team_info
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
                SELECT user_team_id, user_id, league_id, tot_points, wins, losses,
                       team_name, owner_name
                  FROM fantasy_team_info t
                  JOIN fantasy_rosters r ON r.roster_id = t.user_team_id
                  JOIN nfl_players p ON p.player_id = r.player_id
                  WHERE t.user_id = ?
                  ORDER BY r.is_starter DESC, p.position;
                """,
                TEAM_MAPPER,
                userId
        );
    }
}
