package com.example.StartOrBenchAPI.fantasy.teamsinfo;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.FantasyTeamInfoDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class FantasyTeamRepository {
    private final JdbcTemplate jdbc;
    private final SqlLoader sqlLoader;

    public FantasyTeamRepository(JdbcTemplate jdbc, SqlLoader sqlLoader) {
        this.jdbc = jdbc;
        this.sqlLoader = sqlLoader;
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
        String sql = sqlLoader.load("/fantasy/teamsinfo/findById.sql");
        return jdbc.query(sql, TEAM_MAPPER, userTeamId)
                   .stream().findFirst();
    }

    public List<FantasyTeamInfoDto> findByUserId(UUID userId) {
        String sql = sqlLoader.load("/fantasy/teamsinfo/findByUserId.sql");
        return jdbc.query(sql, TEAM_MAPPER, userId);
    }
}
