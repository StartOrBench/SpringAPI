package com.example.StartOrBenchAPI.nflplayers;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.nflplayers.dto.NflPlayerDto;
import com.example.StartOrBenchAPI.nflplayers.dto.NflPlayerSummaryDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class NflPlayerRepository {
    private final JdbcTemplate jdbc;
    private final SqlLoader sqlLoader;

    public NflPlayerRepository(JdbcTemplate jdbc, SqlLoader sqlLoader) {
        this.jdbc = jdbc;
        this.sqlLoader = sqlLoader;
    }

    private static final RowMapper<NflPlayerSummaryDto> NFL_PLAYER_SUMMARY_MAPPER = (rs, rowNum) ->
            new NflPlayerSummaryDto(
                    rs.getObject("player_id", UUID.class),
                    rs.getString("full_name"),
                    rs.getString("position"),
                    rs.getBigDecimal("avg_fantasy_points"),
                    rs.getBigDecimal("prev_week_fantasy_points"),
                    rs.getBigDecimal("total_fantasy_points"),
                    rs.getBigDecimal("projected_fantasy_points")
            );

    private static final RowMapper<NflPlayerDto> NFL_PLAYER_MAPPER = (rs, rowNum) ->
            new NflPlayerDto(
                    rs.getObject("player_id", UUID.class),
                    rs.getString("team_key"),
                    rs.getInt("number"),
                    rs.getString("first_name"),
                    rs.getString("last_name"),
                    rs.getString("full_name"),
                    rs.getString("position"),
                    rs.getString("pos_category"),
                    rs.getBoolean("active"),
                    rs.getString("status"),
                    rs.getString("height"),
                    rs.getInt("weight"),
                    rs.getObject("birthdate", LocalDate.class),
                    rs.getInt("experience"),
                    rs.getString("headshot_url")
            );

    public List<NflPlayerDto> getActivePlayers() {
        String sql = sqlLoader.load("/nflplayers/getActivePlayers.sql");
        return jdbc.query(sql, NFL_PLAYER_MAPPER);
    }

    public List<NflPlayerDto> getActiveByPosition(String position) {
        String sql = sqlLoader.load("/nflplayers/getActiveByPosition.sql");
        return jdbc.query(sql, NFL_PLAYER_MAPPER, position);
    }

    public List<NflPlayerDto> getActiveByPosition(int page, int size, String position) {
        if (page < 0) throw new IllegalArgumentException("Page must be >= 0");
        if (size <= 0 || size > 100) throw new IllegalArgumentException("Size must be between 1 and 100");

        int offset = page * size;
        String sql = sqlLoader.load("/nflplayers/getActiveByPositionPaged.sql");
        return jdbc.query(sql, NFL_PLAYER_MAPPER, position, size, offset);
    }

    public Optional<NflPlayerSummaryDto> findById(UUID playerId) {
        String sql = sqlLoader.load("/nflplayers/findById.sql");
        return jdbc.query(sql, NFL_PLAYER_SUMMARY_MAPPER, playerId)
                   .stream().findFirst();
    }

    public List<NflPlayerDto> findByName(String fullName) {
        String sql = sqlLoader.load("/nflplayers/findByName.sql");
        return jdbc.query(sql, NFL_PLAYER_MAPPER, fullName);
    }

    public List<NflPlayerSummaryDto> searchByName(String query) {
        String sql = sqlLoader.load("/nflplayers/searchByName.sql");
        return jdbc.query(sql, NFL_PLAYER_SUMMARY_MAPPER, "%" + query + "%");
    }
}
