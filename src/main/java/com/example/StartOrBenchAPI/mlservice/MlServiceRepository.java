package com.example.StartOrBenchAPI.mlservice;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.mlservice.dto.MlRecentWeeklyStatsDto;
import com.example.StartOrBenchAPI.nflscores.dto.NflScoresDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

/** Data access for the ML-service-only reads (SERVICE role, see {@link MlServiceController}). */
@Repository
public class MlServiceRepository {
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate namedJdbc;
    private final SqlLoader sqlLoader;

    public MlServiceRepository(JdbcTemplate jdbc, NamedParameterJdbcTemplate namedJdbc, SqlLoader sqlLoader) {
        this.jdbc = jdbc;
        this.namedJdbc = namedJdbc;
        this.sqlLoader = sqlLoader;
    }

    /**
     * Every REG weekly row of the season with week in [fromWeek, toWeek], joined to nfl_player_info for position and
     * name, ordered by week then player. A null position means all positions; otherwise the match is case-insensitive.
     */
    public List<MlRecentWeeklyStatsDto> findRecentWeeklyStats(int season, int fromWeek, int toWeek, String position) {
        String sql = sqlLoader.load("/mlservice/recentPlayerWeeklyStats.sql");
        return jdbc.query(sql, MlRecentWeeklyStatsDto.ROW_MAPPER, season, fromWeek, toWeek, position, position);
    }

    /** All games of one season/week, ordered by kickoff; empty if the scoreboard holds none for that week. */
    public List<NflScoresDto> findScoreboardByWeek(int season, int week) {
        String sql = sqlLoader.load("/mlservice/scoreboardByWeek.sql");
        return namedJdbc.query(sql, new MapSqlParameterSource().addValue("season", season).addValue("week", week),
                NflScoresDto.ROW_MAPPER);
    }
}
