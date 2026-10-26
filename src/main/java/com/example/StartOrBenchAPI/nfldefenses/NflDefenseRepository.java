package com.example.StartOrBenchAPI.nfldefenses;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.nfldefenses.dto.NflDefenseDto;
import com.example.StartOrBenchAPI.nfldefenses.dto.NflDefenseFantasyStatsDto;
import com.example.StartOrBenchAPI.nfldefenses.dto.NflDefenseLiveStatsDto;
import com.example.StartOrBenchAPI.nfldefenses.dto.NflDefenseWeeklyStatsDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SimplePropertySqlParameterSource;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/** Data access for NFL team defenses and their weekly stats. */
@Repository
public class NflDefenseRepository {
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate namedJdbc;
    private final SqlLoader sqlLoader;

    public NflDefenseRepository(JdbcTemplate jdbc, NamedParameterJdbcTemplate namedJdbc, SqlLoader sqlLoader) {
        this.jdbc = jdbc;
        this.namedJdbc = namedJdbc;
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

    /** The defense's fantasy D/ST line (Sleeper) for one week, or empty if it has none. */
    public Optional<NflDefenseFantasyStatsDto> findFantasyStats(String teamAbbr, int season, int week) {
        String sql = sqlLoader.load("/nfldefenses/fantasyStats.sql");
        return jdbc.query(sql, NflDefenseFantasyStatsDto.ROW_MAPPER, teamAbbr, season, week).stream().findFirst();
    }

    /** Every defense's fantasy D/ST line (Sleeper) for one week, for the live ticker's point sum. */
    public List<NflDefenseFantasyStatsDto> findAllFantasyStats(int season, int week) {
        String sql = sqlLoader.load("/nfldefenses/fantasyStatsAll.sql");
        return jdbc.query(sql, NflDefenseFantasyStatsDto.ROW_MAPPER, season, week);
    }

    /** Upserts full D/ST rows from the live job (one statement per row); returns the number of rows written. */
    public int upsertLiveBatch(List<NflDefenseLiveStatsDto> rows) {
        String sql = sqlLoader.load("/upserts/nfl_defense_weekly_stats.sql");
        SqlParameterSource[] batch = rows.stream().map(SimplePropertySqlParameterSource::new).toArray(SqlParameterSource[]::new);
        return Arrays.stream(namedJdbc.batchUpdate(sql, batch)).sum();
    }
}
