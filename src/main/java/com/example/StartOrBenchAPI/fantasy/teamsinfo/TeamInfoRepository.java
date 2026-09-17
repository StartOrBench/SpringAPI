package com.example.StartOrBenchAPI.fantasy.teamsinfo;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.TeamInfoDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Data access for fantasy team info records. */
@Repository
public class TeamInfoRepository {
    private final JdbcTemplate jdbc;
    private final SqlLoader sqlLoader;

    public TeamInfoRepository(JdbcTemplate jdbc, SqlLoader sqlLoader) {
        this.jdbc = jdbc;
        this.sqlLoader = sqlLoader;
    }

    /** Returns the fantasy team info matching the given UUID, or empty if not found. */
    public Optional<TeamInfoDto> findById(UUID userTeamId) {
        String sql = sqlLoader.load("/fantasy/teamsinfo/findById.sql");
        return jdbc.query(sql, TeamInfoDto.ROW_MAPPER, userTeamId)
                   .stream().findFirst();
    }

    /** Returns all fantasy teams belonging to the given user UUID. */
    public List<TeamInfoDto> findByUserId(UUID userId) {
        String sql = sqlLoader.load("/fantasy/teamsinfo/findByUserId.sql");
        return jdbc.query(sql, TeamInfoDto.ROW_MAPPER, userId);
    }

    /** Creates the commissioner's team for a newly-created league. */
    public Optional<TeamInfoDto> createCommissionerTeam(Long leagueId, UUID userId, String teamName) {
        String sql = sqlLoader.load("/fantasy/teamsinfo/createCommissionerTeam.sql");
        return jdbc.query(sql, TeamInfoDto.ROW_MAPPER, leagueId, teamName, userId)
                .stream().findFirst();
    }
}
