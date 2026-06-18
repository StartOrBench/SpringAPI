package com.example.StartOrBenchAPI.fantasy.leagues;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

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
    public Optional<FantasyLeagueDto> findById(Integer leagueId) {
        String sql = sqlLoader.load("/fantasy/leagues/findById.sql");
        return jdbc.query(sql, FantasyLeagueDto.ROW_MAPPER, leagueId)
               .stream().findFirst();
    }

    // TODO
    // New options / endpoints and services to create.

    // Create New League

    // Invite new player to League

    // propose trade

    // Accept / request / deny trades


}
