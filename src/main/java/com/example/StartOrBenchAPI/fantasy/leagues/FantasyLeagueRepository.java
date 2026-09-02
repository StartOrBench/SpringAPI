package com.example.StartOrBenchAPI.fantasy.leagues;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.NewLeagueDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;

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

    // Invite new player to League

    // propose trade

    // Accept / request / deny trades


}
