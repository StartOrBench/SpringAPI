package com.example.StartOrBenchAPI.fantasy.leagues;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.CreateLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.NewLeagueDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.util.Objects;
import java.util.Optional;

/** Data access for fantasy league records. */
@Repository
public class FantasyLeagueRepository {
    private final JdbcTemplate jdbc;
    private final SqlLoader sqlLoader;

    public FantasyLeagueRepository(JdbcTemplate jdbc, SqlLoader sqlLoader) {
        this.jdbc = jdbc;
        this.sqlLoader = sqlLoader;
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
    public Optional<FantasyLeagueDto> createNewLeague(NewLeagueDto request){
        try {
            String sql = sqlLoader.load("/fantasy/leagues/createLeague.sql");

            KeyHolder keyHolder = new GeneratedKeyHolder();

            jdbc.update(sql, request.toParamSource(), keyHolder, new String[]{"league_id"});

            long newId = Objects.requireNonNull(keyHolder.getKey()).longValue();
            return findById(newId);

        } catch (Exception e) {
            // log.error("Failed to create league: {}", e.getMessage(), e);
            return Optional.empty();
        }
    }

    // Invite new player to League

    // propose trade

    // Accept / request / deny trades


}
