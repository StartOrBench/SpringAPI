package com.example.StartOrBenchAPI.fantasy.settlement;

import com.example.StartOrBenchAPI.config.SqlLoader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Data access for weekly settlement of native leagues. */
@Repository
public class SettlementRepository {
    /** The week's games: total, and how many are not finished. */
    public record GameCounts(int total, int unfinished) {}

    /** A scheduled game; home or away is null only for a bye. */
    public record WeekMatchup(long matchupId, UUID home, UUID away) {}

    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate namedJdbc;
    private final SqlLoader sqlLoader;

    public SettlementRepository(JdbcTemplate jdbc, NamedParameterJdbcTemplate namedJdbc, SqlLoader sqlLoader) {
        this.jdbc = jdbc;
        this.namedJdbc = namedJdbc;
        this.sqlLoader = sqlLoader;
    }

    public List<Long> eligibleLeagues(int season, int week) {
        return jdbc.queryForList(sqlLoader.load("/fantasy/settlement/eligibleLeagues.sql"), Long.class, season, week);
    }

    public GameCounts gameCounts(int season, int week) {
        return jdbc.queryForObject(sqlLoader.load("/fantasy/settlement/gameCounts.sql"),
                (rs, i) -> new GameCounts(rs.getInt("total"), rs.getInt("unfinished")), season, week);
    }

    public int lineupRowCount(long leagueId, int season, int week) {
        Integer n = jdbc.queryForObject(sqlLoader.load("/fantasy/settlement/lineupRowCount.sql"),
                Integer.class, leagueId, season, week);
        return n == null ? 0 : n;
    }

    List<StarterRow> starters(long leagueId, int season, int week) {
        return jdbc.query(sqlLoader.load("/fantasy/settlement/starters.sql"), StarterRow.ROW_MAPPER, leagueId, season, week);
    }

    /** The week's games, row-locked until the surrounding transaction ends. */
    public List<WeekMatchup> lockWeekMatchups(long leagueId, int season, int week) {
        return jdbc.query(sqlLoader.load("/fantasy/settlement/weekMatchups.sql"),
                (rs, i) -> new WeekMatchup(rs.getLong("matchup_id"), rs.getObject("home", UUID.class),
                        rs.getObject("away", UUID.class)), leagueId, season, week);
    }

    /** Writes the result of one game; does nothing if it was already settled. */
    public void settleMatchup(long matchupId, BigDecimal home, BigDecimal away, String result) {
        jdbc.update(sqlLoader.load("/fantasy/settlement/settleMatchup.sql"), home, away, result, matchupId);
    }

    public void recomputeStandings(long leagueId) {
        namedJdbc.update(sqlLoader.load("/fantasy/settlement/recomputeStandings.sql"),
                new MapSqlParameterSource("leagueId", leagueId));
    }

    public void copyLineupForward(long leagueId, int season, int fromWeek) {
        jdbc.update(sqlLoader.load("/fantasy/settlement/copyLineupForward.sql"), leagueId, season, fromWeek);
    }

    public void advance(long leagueId, int currentWeek, String status) {
        jdbc.update(sqlLoader.load("/fantasy/settlement/advance.sql"), currentWeek, status, leagueId);
    }
}
