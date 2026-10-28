package com.example.StartOrBenchAPI.fantasy.rosters;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.rosters.dto.FantasyRosterDto;
import com.example.StartOrBenchAPI.fantasy.rosters.dto.RosteredAssetDto;
import com.example.StartOrBenchAPI.fantasy.rosters.dto.RosterPlayerDto;
import com.example.StartOrBenchAPI.fantasy.rosters.dto.RosterUpdateDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Data access for fantasy roster records. */
@Repository
public class FantasyRosterRepository {
    private final JdbcTemplate jdbc;
    private final SqlLoader sqlLoader;
    private final NamedParameterJdbcTemplate namedJdbc;

    public FantasyRosterRepository(JdbcTemplate jdbc, SqlLoader sqlLoader, NamedParameterJdbcTemplate namedJdbc) {
        this.jdbc = jdbc;
        this.sqlLoader = sqlLoader;
        this.namedJdbc = namedJdbc;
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

    /** Every player and defense rostered by any team in the league; anyone else is a free agent. */
    public List<RosteredAssetDto> findAssetsByLeagueId(Long leagueId) {
        String sql = sqlLoader.load("/fantasy/rosters/findAssetsByLeagueId.sql");
        return jdbc.query(sql, RosteredAssetDto.ROW_MAPPER, leagueId);
    }

    /** Returns all roster entries (with player/defense names) for the given user's team in the given league. */
    public List<RosterPlayerDto> findByUserIdAndLeagueId(UUID userId, Long leagueId) {
        String sql = sqlLoader.load("/fantasy/rosters/findByUserIdAndLeagueId.sql");
        return jdbc.query(sql, RosterPlayerDto.ROW_MAPPER, userId, leagueId);
    }

    /**
     * Replaces every roster in the batch: clears each distinct roster_id once, then inserts all rows.
     * Must run inside a transaction so a failed insert can't leave a roster empty.
     * Returns number of fantasy_rosters records inserted.
     */
    public int replaceFantasyRosters(List<RosterUpdateDto> rows) {
        SqlParameterSource[] clears = rows.stream()
                .map(RosterUpdateDto::rosterId)
                .distinct()
                .map(rosterId -> new MapSqlParameterSource("rosterId", rosterId))
                .toArray(SqlParameterSource[]::new);
        namedJdbc.batchUpdate(sqlLoader.load("/upserts/fantasy_rosters_clear.sql"), clears);

        SqlParameterSource[] inserts = rows.stream().map(
                        r -> new MapSqlParameterSource()
                                .addValue("rosterId", r.rosterId())
                                .addValue("playerId", r.playerId())
                                .addValue("defId", r.defId())
                                .addValue("isStarter", r.isStarter()))
                .toArray(SqlParameterSource[]::new);
        return namedJdbc.batchUpdate(sqlLoader.load("/upserts/fantasy_rosters_insert.sql"), inserts).length;
    }

    /** Returns the team's roster entries with player/defense names and positions, starters first. */
    public List<RosterPlayerDto> findDetailedByTeamId(UUID teamId) {
        String sql = sqlLoader.load("/fantasy/rosters/findDetailedByTeamId.sql");
        return jdbc.query(sql, RosterPlayerDto.ROW_MAPPER, teamId);
    }

    /** Like findDetailedByTeamId but row-locks the entries until the surrounding transaction ends. */
    public List<RosterPlayerDto> lockRosterForLineup(UUID teamId) {
        String sql = sqlLoader.load("/fantasy/rosters/lockRosterForLineup.sql");
        return jdbc.query(sql, RosterPlayerDto.ROW_MAPPER, teamId);
    }

    /**
     * Makes exactly the given roster entries (fantasy_rosters.id) the team's starters and benches the rest.
     * Returns the number of entries whose status changed.
     */
    public int setStarters(UUID teamId, List<Integer> starterEntryIds) {
        String sql = sqlLoader.load("/fantasy/rosters/setStarters.sql");
        // an empty IN () is invalid SQL; ids are positive serials, so -1 matches nothing
        List<Integer> ids = starterEntryIds.isEmpty() ? List.of(-1) : starterEntryIds;
        return namedJdbc.update(sql, new org.springframework.jdbc.core.namedparam.MapSqlParameterSource()
                .addValue("rosterId", teamId)
                .addValue("ids", ids));
    }
}
