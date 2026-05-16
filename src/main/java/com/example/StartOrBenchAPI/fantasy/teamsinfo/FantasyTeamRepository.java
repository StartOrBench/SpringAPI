package com.example.StartOrBenchAPI.fantasy.teamsinfo;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.FantasyTeamInfoDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Data access for fantasy team info records. */
@Repository
public class FantasyTeamRepository {
    private final JdbcTemplate jdbc;
    private final SqlLoader sqlLoader;

    public FantasyTeamRepository(JdbcTemplate jdbc, SqlLoader sqlLoader) {
        this.jdbc = jdbc;
        this.sqlLoader = sqlLoader;
    }

    /** Returns the fantasy team info matching the given UUID, or empty if not found. */
    public Optional<FantasyTeamInfoDto> findById(UUID userTeamId) {
        String sql = sqlLoader.load("/fantasy/teamsinfo/findById.sql");
        return jdbc.query(sql, FantasyTeamInfoDto.ROW_MAPPER, userTeamId)
                   .stream().findFirst();
    }

    /** Returns all fantasy teams belonging to the given user UUID. */
    public List<FantasyTeamInfoDto> findByUserId(UUID userId) {
        String sql = sqlLoader.load("/fantasy/teamsinfo/findByUserId.sql");
        return jdbc.query(sql, FantasyTeamInfoDto.ROW_MAPPER, userId);
    }
}
