package com.example.StartOrBenchAPI.nflplayers;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.nflplayers.dto.NflPlayerDto;
import com.example.StartOrBenchAPI.nflplayers.dto.NflPlayerSummaryDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SimplePropertySqlParameterSource;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Data access for NFL player records. */
@Repository
public class NflPlayerRepository {
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate namedJdbc;
    private final SqlLoader sqlLoader;

    public NflPlayerRepository(JdbcTemplate jdbc, SqlLoader sqlLoader, NamedParameterJdbcTemplate namedJdbc) {
        this.jdbc = jdbc;
        this.namedJdbc = namedJdbc;
        this.sqlLoader = sqlLoader;
    }

    /** Returns all active players. */
    public List<NflPlayerDto> getActivePlayers() {
        String sql = sqlLoader.load("/nflplayers/getActivePlayers.sql");
        return jdbc.query(sql, NflPlayerDto.ROW_MAPPER);
    }

    /** Returns all active players for the given position. */
    public List<NflPlayerDto> getActiveByPosition(String position) {
        String sql = sqlLoader.load("/nflplayers/getActiveByPosition.sql");
        return jdbc.query(sql, NflPlayerDto.ROW_MAPPER, position);
    }

    /** Returns a paginated list of active players for the given position. Throws IllegalArgumentException if page or size are out of range. */
    public List<NflPlayerDto> getActiveByPosition(int page, int size, String position) {
        if (page < 0) throw new IllegalArgumentException("Page must be >= 0");
        if (size <= 0 || size > 100) throw new IllegalArgumentException("Size must be between 1 and 100");

        int offset = page * size;
        String sql = sqlLoader.load("/nflplayers/getActiveByPositionPaged.sql");
        return jdbc.query(sql, NflPlayerDto.ROW_MAPPER, position, size, offset);
    }

    /**
     * Returns the player matching the given UUID, or empty if not found.
     *
     * @param week pins {@code projectedFantasyPoints} to this week's projection (e.g. a league's
     *             current_week, to agree with a matchup total computed for the same week); null
     *             falls back to the latest week with projections loaded.
     */
    public Optional<NflPlayerSummaryDto> findById(UUID playerId, Integer week) {
        String sql = sqlLoader.load("/nflplayers/findById.sql");
        return jdbc.query(sql, NflPlayerSummaryDto.ROW_MAPPER, week, playerId)
                   .stream().findFirst();
    }

    /** Returns players whose full name exactly matches the given string. */
    public List<NflPlayerDto> findByName(String fullName) {
        String sql = sqlLoader.load("/nflplayers/findByName.sql");
        return jdbc.query(sql, NflPlayerDto.ROW_MAPPER, fullName);
    }

    /** Returns up to 50 players whose full name contains the given query (case-insensitive). */
    public List<NflPlayerSummaryDto> searchByName(String query) {
        String sql = sqlLoader.load("/nflplayers/searchByName.sql");
        return jdbc.query(sql, NflPlayerSummaryDto.ROW_MAPPER, "%" + query + "%");
    }

    /** Upserts link rows, then the info rows that reference them. Returns the info rows actually written. */
    public int upsertBatch(List<NflPlayerDto> rows) {
        SqlParameterSource[] batch = rows.stream().map(SimplePropertySqlParameterSource::new).toArray(SqlParameterSource[]::new);
        namedJdbc.batchUpdate(sqlLoader.load("/upserts/nfl_player_id_link.sql"), batch);
        return Arrays.stream(namedJdbc.batchUpdate(sqlLoader.load("/upserts/nfl_player_info.sql"), batch)).sum();
    }
}
