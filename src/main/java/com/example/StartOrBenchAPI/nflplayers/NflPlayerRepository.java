package com.example.StartOrBenchAPI.nflplayers;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.nflplayers.dto.NflPlayerDto;
import com.example.StartOrBenchAPI.nflplayers.dto.NflPlayerSummaryDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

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

    public List<NflPlayerDto> getActivePlayers() {
        String sql = sqlLoader.load("/nflplayers/getActivePlayers.sql");
        return jdbc.query(sql, NflPlayerDto.ROW_MAPPER);
    }

    public List<NflPlayerDto> getActiveByPosition(String position) {
        String sql = sqlLoader.load("/nflplayers/getActiveByPosition.sql");
        return jdbc.query(sql, NflPlayerDto.ROW_MAPPER, position);
    }

    public List<NflPlayerDto> getActiveByPosition(int page, int size, String position) {
        if (page < 0) throw new IllegalArgumentException("Page must be >= 0");
        if (size <= 0 || size > 100) throw new IllegalArgumentException("Size must be between 1 and 100");

        int offset = page * size;
        String sql = sqlLoader.load("/nflplayers/getActiveByPositionPaged.sql");
        return jdbc.query(sql, NflPlayerDto.ROW_MAPPER, position, size, offset);
    }

    public Optional<NflPlayerSummaryDto> findById(UUID playerId) {
        String sql = sqlLoader.load("/nflplayers/findById.sql");
        return jdbc.query(sql, NflPlayerSummaryDto.ROW_MAPPER, playerId)
                   .stream().findFirst();
    }

    public List<NflPlayerDto> findByName(String fullName) {
        String sql = sqlLoader.load("/nflplayers/findByName.sql");
        return jdbc.query(sql, NflPlayerDto.ROW_MAPPER, fullName);
    }

    public List<NflPlayerSummaryDto> searchByName(String query) {
        String sql = sqlLoader.load("/nflplayers/searchByName.sql");
        return jdbc.query(sql, NflPlayerSummaryDto.ROW_MAPPER, "%" + query + "%");
    }
}
