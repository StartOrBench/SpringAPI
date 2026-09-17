package com.example.StartOrBenchAPI.fantasy.rosters;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.rosters.dto.FantasyRosterDto;
import com.example.StartOrBenchAPI.fantasy.rosters.dto.RosterPlayerDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Data access for fantasy roster records. */
@Repository
public class FantasyRosterRepository {
    private final JdbcTemplate jdbc;
    private final SqlLoader sqlLoader;

    public FantasyRosterRepository(JdbcTemplate jdbc, SqlLoader sqlLoader) {
        this.jdbc = jdbc;
        this.sqlLoader = sqlLoader;
    }

    /** Returns the roster entry matching the given surrogate ID, or empty if not found. */
    public Optional<FantasyRosterDto> findById(int id) {
        String sql = sqlLoader.load("/fantasy/rosters/findById.sql");
        return jdbc.query(sql, FantasyRosterDto.ROW_MAPPER, id)
                   .stream().findFirst();
    }

    /** Returns all roster entries for the given roster UUID. */
    public List<FantasyRosterDto> findByRosterId(UUID rosterId) {
        String sql = sqlLoader.load("/fantasy/rosters/findByRosterId.sql");
        return jdbc.query(sql, FantasyRosterDto.ROW_MAPPER, rosterId);
    }

    /** Returns roster entries for one fantasy team only when it belongs to the given user. */
    public List<FantasyRosterDto> findByUserIdAndRosterId(UUID userId, UUID rosterId) {
        String sql = sqlLoader.load("/fantasy/rosters/findByUserIdAndRosterId.sql");
        return jdbc.query(sql, FantasyRosterDto.ROW_MAPPER, userId, rosterId);
    }

    /** Returns all roster entries belonging to the given user UUID. */
    public List<FantasyRosterDto> findByUserId(UUID userId) {
        String sql = sqlLoader.load("/fantasy/rosters/findByUserId.sql");
        return jdbc.query(sql, FantasyRosterDto.ROW_MAPPER, userId);
    }

    /** Returns all roster entries (with player/defense names) for the given user's team in the given league. */
    public List<RosterPlayerDto> findByUserIdAndLeagueId(UUID userId, Long leagueId) {
        String sql = sqlLoader.load("/fantasy/rosters/findByUserIdAndLeagueId.sql");
        return jdbc.query(sql, RosterPlayerDto.ROW_MAPPER, userId, leagueId);
    }
}
