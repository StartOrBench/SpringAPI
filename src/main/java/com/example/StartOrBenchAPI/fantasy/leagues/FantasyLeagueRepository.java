package com.example.StartOrBenchAPI.fantasy.leagues;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.LeagueUpdateDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.NewLeagueDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Data access for fantasy league records. */
@Repository
public class FantasyLeagueRepository {
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate namedJdbc;
    private final SqlLoader sqlLoader;
    private final ObjectMapper objectMapper;

    public FantasyLeagueRepository(JdbcTemplate jdbc, SqlLoader sqlLoader, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.namedJdbc = new NamedParameterJdbcTemplate(jdbc);
        this.sqlLoader = sqlLoader;
        this.objectMapper = objectMapper;
    }

    /** Returns the fantasy league matching the given ID, or empty if not found. */
    public Optional<FantasyLeagueDto> findById(Long leagueId) {
        String sql = sqlLoader.load("/fantasy/leagues/findById.sql");
        return jdbc.query(sql, FantasyLeagueDto.ROW_MAPPER, leagueId)
               .stream().findFirst();
    }

    /**
     * Returns a FantasyLeagueDto
     * Expects a League CreateRequestDto as argument values
    **/
    public Optional<FantasyLeagueDto> createNewLeague(NewLeagueDto request) {
        try {
            String sql = sqlLoader.load("/fantasy/leagues/createLeague.sql");
            MapSqlParameterSource parameters = new MapSqlParameterSource()
                    .addValue("commissionerId", request.commissionerId())
                    .addValue("season", request.season())
                    .addValue("leagueName", request.leagueName())
                    .addValue("visibility", request.visibility().name())
                    .addValue("joinPolicy", request.joinPolicy().name())
                    .addValue("maxRosterSize", request.maxRosterSize())
                    .addValue("numTeams", request.numTeams())
                    .addValue("rulesJson", objectMapper.writeValueAsString(request.rulesJson()));

            Long newId = namedJdbc.queryForObject(sql, parameters, Long.class);
            return findById(newId);
        } catch (JsonProcessingException e) {
            // log.error("Failed to create league: {}", e.getMessage(), e);
            return Optional.empty();
        }
    }

    /** True if userId is the commissioner (owner) of the given league. */
    public boolean isCommissioner(Long leagueId, UUID userId) {
        String sql = sqlLoader.load("/fantasy/leagues/isCommissioner.sql");
        Boolean result = jdbc.queryForObject(sql, Boolean.class, leagueId, userId);
        return Boolean.TRUE.equals(result);
    }

    /**
     * True if userId may delete the league: its commissioner, or — for an imported (non-SOB) league,
     * which has no commissioner — any user linked to one of its teams.
     */
    public boolean canDeleteLeague(Long leagueId, UUID userId) {
        String sql = sqlLoader.load("/fantasy/leagues/canDeleteLeague.sql");
        Boolean result = jdbc.queryForObject(sql, Boolean.class, leagueId, userId, userId);
        return Boolean.TRUE.equals(result);
    }

    /** Number of teams currently in the league. */
    public int countTeams(Long leagueId) {
        String sql = sqlLoader.load("/fantasy/leagues/countTeams.sql");
        Integer count = jdbc.queryForObject(sql, Integer.class, leagueId);
        return count == null ? 0 : count;
    }

    /** Applies the non-null fields of the update and returns the league, or empty if it doesn't exist. */
    public Optional<FantasyLeagueDto> updateLeague(Long leagueId, LeagueUpdateDto update) {
        try {
            String sql = sqlLoader.load("/fantasy/leagues/updateLeague.sql");
            MapSqlParameterSource parameters = new MapSqlParameterSource()
                    .addValue("leagueId", leagueId)
                    .addValue("leagueName", update.leagueName())
                    .addValue("visibility", update.visibility() == null ? null : update.visibility().name())
                    .addValue("joinPolicy", update.joinPolicy() == null ? null : update.joinPolicy().name())
                    .addValue("numTeams", update.numTeams())
                    .addValue("rosterSize", update.maxRosterSize())
                    .addValue("rulesJson", update.rulesJson() == null ? null : objectMapper.writeValueAsString(update.rulesJson()));

            List<Long> updated = namedJdbc.queryForList(sql, parameters, Long.class);
            return updated.isEmpty() ? Optional.empty() : findById(leagueId);
        } catch (JsonProcessingException e) {
            // not "empty": the caller reads empty as "league not found"
            throw new IllegalStateException("Unable to serialize league rules", e);
        }
    }

    /**
     * Deletes the league; its teams, rosters, schedule and matchups go with it via ON DELETE CASCADE.
     * Returns true if a league was deleted.
     */
    public boolean deleteLeague(Long leagueId) {
        String sql = sqlLoader.load("/fantasy/leagues/deleteLeague.sql");
        return jdbc.update(sql, leagueId) > 0;
    }

    /** Sets (or rotates) the league's shareable join code. */
    public void setJoinCode(Long leagueId, String joinCode) {
        String sql = sqlLoader.load("/fantasy/leagues/setJoinCode.sql");
        jdbc.update(sql, joinCode, leagueId);
    }

    /** Clears the league's join code, disabling code-based joining. */
    public void clearJoinCode(Long leagueId) {
        String sql = sqlLoader.load("/fantasy/leagues/clearJoinCode.sql");
        jdbc.update(sql, leagueId);
    }

    /** The league's current join code, or empty if none is set. */
    public Optional<String> findJoinCode(Long leagueId) {
        String sql = sqlLoader.load("/fantasy/leagues/findJoinCode.sql");
        return jdbc.query(sql, rs -> rs.next() ? Optional.ofNullable(rs.getString("join_code")) : Optional.empty(),
                leagueId);
    }

    /** The id of the league with this join code, or empty if no league has it. */
    public Optional<Long> findLeagueIdByJoinCode(String joinCode) {
        String sql = sqlLoader.load("/fantasy/leagues/findLeagueIdByJoinCode.sql");
        return jdbc.query(sql, (rs, rowNum) -> rs.getLong("league_id"), joinCode).stream().findFirst();
    }

    /**
     * Row-locks the league and returns its num_teams, so concurrent joins-by-code for one league run
     * one at a time and can't both take the last slot. Empty if the league no longer exists.
     */
    public Optional<Integer> lockNumTeams(Long leagueId) {
        String sql = sqlLoader.load("/fantasy/leagues/lockNumTeams.sql");
        return jdbc.queryForList(sql, Integer.class, leagueId).stream().findFirst();
    }

    // Invite new player to League

    // propose trade

    // Accept / request / deny trades

}
