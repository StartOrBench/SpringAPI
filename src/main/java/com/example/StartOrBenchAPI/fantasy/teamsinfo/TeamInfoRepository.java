package com.example.StartOrBenchAPI.fantasy.teamsinfo;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.TeamInfoDto;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.TeamStandingsDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Data access for fantasy team info records. */
@Repository
public class TeamInfoRepository {
    private final JdbcTemplate jdbc;
    private final SqlLoader sqlLoader;
    private final NamedParameterJdbcTemplate namedJdbc;

    public TeamInfoRepository(JdbcTemplate jdbc, SqlLoader sqlLoader) {
        this.jdbc = jdbc;
        this.sqlLoader = sqlLoader;
        this.namedJdbc = new NamedParameterJdbcTemplate(jdbc);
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

    /** True if userId owns a team in the same league as the team identified by teamId. */
    public boolean isLeagueMate(UUID userId, UUID teamId) {
        String sql = sqlLoader.load("/fantasy/teamsinfo/isLeagueMate.sql");
        Boolean result = jdbc.queryForObject(sql, Boolean.class, userId, teamId);
        return Boolean.TRUE.equals(result);
    }

    /** True if userId owns a team in the given league. */
    public boolean isLeagueMember(UUID userId, Long leagueId) {
        String sql = sqlLoader.load("/fantasy/teamsinfo/isLeagueMember.sql");
        Boolean result = jdbc.queryForObject(sql, Boolean.class, userId, leagueId);
        return Boolean.TRUE.equals(result);
    }

    /** Returns number of fantasy_team_info records upserted. */
    public int upsertLeagueStandings(List<TeamStandingsDto> teams) {
        String sql = sqlLoader.load("/upserts/fantasy_standings_weekly.sql");
        SqlParameterSource[] batch = teams.stream().map(
               t -> new MapSqlParameterSource()
                       .addValue("leagueId", t.leagueId())
                       .addValue("providerTeamId", t.providerTeamId())
                       .addValue("totPoints", t.totPoints())
                       .addValue("wins", t.wins())
                       .addValue("losses", t.losses())
                       .addValue("teamName", t.teamName())
                       .addValue("ownerName", t.ownerName()))
                .toArray(SqlParameterSource[]::new);
        return namedJdbc.batchUpdate(sql, batch).length;
    }

    /** Creates the commissioner's team for a newly-created league. */
    public Optional<TeamInfoDto> createCommissionerTeam(Long leagueId, UUID userId, String teamName) {
        String sql = sqlLoader.load("/fantasy/teamsinfo/createCommissionerTeam.sql");
        return jdbc.query(sql, TeamInfoDto.ROW_MAPPER, leagueId, teamName, userId)
                .stream().findFirst();
    }
}
