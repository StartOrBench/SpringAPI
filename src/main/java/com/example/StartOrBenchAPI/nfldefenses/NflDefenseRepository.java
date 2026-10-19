package com.example.StartOrBenchAPI.nfldefenses;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.nfldefenses.dto.NflDefenseDto;
import com.example.StartOrBenchAPI.nfldefenses.dto.NflDefenseWeeklyStatsDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/** Data access for NFL team defenses and their weekly stats. */
@Repository
public class NflDefenseRepository {
    private final JdbcTemplate jdbc;
    private final SqlLoader sqlLoader;

    public NflDefenseRepository(JdbcTemplate jdbc, SqlLoader sqlLoader) {
        this.jdbc = jdbc;
        this.sqlLoader = sqlLoader;
    }

    /** Every team defense, ordered by team name. */
    public List<NflDefenseDto> findAll() {
        String sql = sqlLoader.load("/nfldefenses/findAll.sql");
        return jdbc.query(sql, NflDefenseDto.ROW_MAPPER);
    }

    /** The defense for the team abbreviation (e.g. "KC"), or empty if there is none. */
    public Optional<NflDefenseDto> findByTeamAbbr(String teamAbbr) {
        String sql = sqlLoader.load("/nfldefenses/findByTeamAbbr.sql");
        return jdbc.query(sql, NflDefenseDto.ROW_MAPPER, teamAbbr).stream().findFirst();
    }

    /** The defense's regular-season stats for one week, or empty if it has none. */
    public Optional<NflDefenseWeeklyStatsDto> findWeeklyStats(String teamAbbr, int season, int week) {
        String sql = sqlLoader.load("/nfldefenses/weeklyStats.sql");
        return jdbc.query(sql, NflDefenseWeeklyStatsDto.ROW_MAPPER, teamAbbr, season, week).stream().findFirst();
    }
}
