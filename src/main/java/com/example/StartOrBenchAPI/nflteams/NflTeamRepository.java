package com.example.StartOrBenchAPI.nflteams;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.nflplayers.dto.NflPlayerSummaryDto;
import com.example.StartOrBenchAPI.nflplayers.enums.NflPosition;
import com.example.StartOrBenchAPI.nflteams.dto.NflTeamDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/** Data access for NFL team records and roster data. */
@Repository
public class NflTeamRepository {
    private final JdbcTemplate jdbc;
    private final SqlLoader sqlLoader;

    public NflTeamRepository(JdbcTemplate jdbc, SqlLoader sqlLoader) {
        this.jdbc = jdbc;
        this.sqlLoader = sqlLoader;
    }

    /** Returns the team matching the given team key, or empty if not found. */
    public Optional<NflTeamDto> findByTeamKey(String teamKey) {
        String sql = sqlLoader.load("/nflteams/findByTeamKey.sql");
        return jdbc.query(sql, NflTeamDto.ROW_MAPPER, teamKey)
                   .stream().findFirst();
    }

    /** Returns player stat summaries for the given team filtered by position. */
    public List<NflPlayerSummaryDto> getNflRosterPositionStatsSummary(String teamKey, NflPosition position) {
        String sql = sqlLoader.load("/nflteams/getRosterPositionStatsSummary.sql");
        return jdbc.query(sql, NflPlayerSummaryDto.ROW_MAPPER, teamKey, position.toString());
    }

    /** Returns player stat summaries for all players on the given team's roster. */
    public List<NflPlayerSummaryDto> getNflRosterStatsSummary(String teamKey) {
        String sql = sqlLoader.load("/nflteams/getRosterStatsSummary.sql");
        return jdbc.query(sql, NflPlayerSummaryDto.ROW_MAPPER, teamKey);
    }
}
