package com.example.StartOrBenchAPI.fantasy.rosters;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.rosters.dto.FantasyRosterDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class FantasyRosterRepository {
    private final JdbcTemplate jdbc;
    private final SqlLoader sqlLoader;

    public FantasyRosterRepository(JdbcTemplate jdbc, SqlLoader sqlLoader) {
        this.jdbc = jdbc;
        this.sqlLoader = sqlLoader;
    }

    private static final RowMapper<FantasyRosterDto> ROSTER_MAPPER = (rs, rowNum) ->
            new FantasyRosterDto(
                    rs.getInt("id"),
                    (UUID) rs.getObject("roster_id"),
                    (UUID) rs.getObject("player_id"),
                    (UUID) rs.getObject("def_id"),
                    rs.getBoolean("is_starter"),
                    rs.getObject("created_at", java.time.OffsetDateTime.class),
                    rs.getObject("updated_at", java.time.OffsetDateTime.class),
                    rs.getString("team_abbr")
            );

    public Optional<FantasyRosterDto> findById(int id) {
        String sql = sqlLoader.load("/fantasy/rosters/findById.sql");
        return jdbc.query(sql, ROSTER_MAPPER, id)
                   .stream().findFirst();
    }

    public List<FantasyRosterDto> findByRosterId(UUID rosterId) {
        String sql = sqlLoader.load("/fantasy/rosters/findByRosterId.sql");
        return jdbc.query(sql, ROSTER_MAPPER, rosterId);
    }

    public List<FantasyRosterDto> findByUserId(UUID userId) {
        String sql = sqlLoader.load("/fantasy/rosters/findByUserId.sql");
        return jdbc.query(sql, ROSTER_MAPPER, userId);
    }
}
