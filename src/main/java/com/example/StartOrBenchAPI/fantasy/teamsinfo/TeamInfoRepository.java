package com.example.StartOrBenchAPI.fantasy.teamsinfo;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.TeamInfoDto;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.TeamStandingsDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Data access for fantasy team info records. */
@Repository
public class TeamInfoRepository {
    private final JdbcTemplate jdbc;
    private final SqlLoader sqlLoader;
    private final NamedParameterJdbcTemplate namedJdbc;

    public TeamInfoRepository(JdbcTemplate jdbc, SqlLoader sqlLoader, NamedParameterJdbcTemplate namedJdbc) {
        this.jdbc = jdbc;
        this.sqlLoader = sqlLoader;
        this.namedJdbc = namedJdbc;
    }

    /** Returns the fantasy team info matching the given UUID, or empty if not found. */
    public Optional<TeamInfoDto> findById(UUID userTeamId) {
        String sql = sqlLoader.load("/fantasy/teamsinfo/findById.sql");
        return jdbc.query(sql, TeamInfoDto.ROW_MAPPER, userTeamId)
                   .stream().findFirst();
    }

    /** Returns the user's team in the given league, or empty if they have none (one team per user per league). */
    public Optional<TeamInfoDto> findByUserIdAndLeagueId(UUID userId, Long leagueId) {
        String sql = sqlLoader.load("/fantasy/teamsinfo/findByUserIdAndLeagueId.sql");
        return jdbc.query(sql, TeamInfoDto.ROW_MAPPER, userId, leagueId).stream().findFirst();
    }

    /** Returns all fantasy teams belonging to the given user UUID. */
    public List<TeamInfoDto> findByUserId(UUID userId) {
        String sql = sqlLoader.load("/fantasy/teamsinfo/findByUserId.sql");
        return jdbc.query(sql, TeamInfoDto.ROW_MAPPER, userId);
    }

    /**
     * Returns every team in the given league, ordered wins desc, losses asc, tot_points desc
     * (standard record-then-points-for tiebreak) so callers get standings order for free.
     */
    public List<TeamInfoDto> findByLeagueId(Long leagueId) {
        String sql = sqlLoader.load("/fantasy/teamsinfo/findByLeagueId.sql");
        return jdbc.query(sql, TeamInfoDto.ROW_MAPPER, leagueId);
    }

    /** True if userId owns a team in the same league as the team identified by teamId. */
    public boolean isLeagueMate(UUID userId, UUID teamId) {
        String sql = sqlLoader.load("/fantasy/teamsinfo/isLeagueMate.sql");
        Boolean result = jdbc.queryForObject(sql, Boolean.class, userId, teamId);
        return Boolean.TRUE.equals(result);
    }

    /** True if userId is the owner of the team identified by teamId. */
    public boolean isTeamOwner(UUID userId, UUID teamId) {
        String sql = sqlLoader.load("/fantasy/teamsinfo/isTeamOwner.sql");
        Boolean result = jdbc.queryForObject(sql, Boolean.class, teamId, userId);
        return Boolean.TRUE.equals(result);
    }

    /** True if userId owns a team in the given league. */
    public boolean isLeagueMember(UUID userId, Long leagueId) {
        String sql = sqlLoader.load("/fantasy/teamsinfo/isLeagueMember.sql");
        Boolean result = jdbc.queryForObject(sql, Boolean.class, userId, leagueId);
        return Boolean.TRUE.equals(result);
    }

    /**
     * Upserts every team's standings, then sets each league's current_week to the week its rows carry.
     * Must run inside a transaction so the standings and weeks land together.
     * Returns number of fantasy_team_info records upserted.
     */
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
        int upserted = namedJdbc.batchUpdate(sql, batch).length;

        // every row of a league carries the same week, so one update per league is enough
        Map<Long, Integer> weekByLeague = new LinkedHashMap<>();
        teams.stream()
                .filter(t -> t.currentWeek() != null)
                .forEach(t -> weekByLeague.put(t.leagueId(), t.currentWeek()));
        if (!weekByLeague.isEmpty()) {
            SqlParameterSource[] weeks = weekByLeague.entrySet().stream()
                    .map(e -> new MapSqlParameterSource()
                            .addValue("leagueId", e.getKey())
                            .addValue("currentWeek", e.getValue()))
                    .toArray(SqlParameterSource[]::new);
            namedJdbc.batchUpdate(sqlLoader.load("/upserts/fantasy_leagues_current_week.sql"), weeks);
        }
        return upserted;
    }

    /** Creates a user's team in a league (the commissioner's at league creation, an invitee's on accepting). */
    public Optional<TeamInfoDto> createTeam(Long leagueId, UUID userId, String teamName) {
        String sql = sqlLoader.load("/fantasy/teamsinfo/createTeam.sql");
        return jdbc.query(sql, TeamInfoDto.ROW_MAPPER, leagueId, teamName, userId)
                .stream().findFirst();
    }
}
