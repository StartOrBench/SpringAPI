package com.example.StartOrBenchAPI.fantasy.season;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.season.dto.MatchupDto;
import com.example.StartOrBenchAPI.fantasy.season.dto.StandingDto;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/** Data access for a native league's season: status, schedule, matchups, weekly lineups and standings. */
@Repository
public class SeasonRepository {
    private final JdbcTemplate jdbc;
    private final SqlLoader sqlLoader;
    private final ObjectMapper objectMapper;

    public SeasonRepository(JdbcTemplate jdbc, SqlLoader sqlLoader, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.sqlLoader = sqlLoader;
        this.objectMapper = objectMapper;
    }

    /** The league's season columns, or empty if there is no such league. */
    public Optional<SeasonLeague> findLeague(Long leagueId) {
        return jdbc.query(sqlLoader.load("/fantasy/season/findLeague.sql"), this::mapLeague, leagueId)
                .stream().findFirst();
    }

    /** Like findLeague but row-locks the league until the surrounding transaction ends. */
    public Optional<SeasonLeague> lockLeague(Long leagueId) {
        return jdbc.query(sqlLoader.load("/fantasy/season/lockLeague.sql"), this::mapLeague, leagueId)
                .stream().findFirst();
    }

    private SeasonLeague mapLeague(java.sql.ResultSet rs, int rowNum) throws SQLException {
        JsonNode rules;
        try {
            String json = rs.getString("league_rules");
            rules = json == null ? null : objectMapper.readTree(json);
        } catch (JsonProcessingException e) {
            throw new SQLException("Unable to read league_rules JSON", e);
        }
        return new SeasonLeague(
                rs.getLong("league_id"), rs.getString("provider"), rs.getString("status"), rs.getInt("season"),
                rs.getInt("num_teams"), rs.getObject("num_weeks", Integer.class), rs.getObject("start_week", Integer.class),
                rs.getObject("current_week", Integer.class), rules);
    }

    public void setStatus(Long leagueId, String status) {
        jdbc.update(sqlLoader.load("/fantasy/season/setStatus.sql"), status, leagueId);
    }

    /** Puts the league IN_SEASON with its season length and first week; current_week starts at startWeek. */
    public void activate(Long leagueId, int numWeeks, int startWeek) {
        jdbc.update(sqlLoader.load("/fantasy/season/activate.sql"), numWeeks, startWeek, startWeek, leagueId);
    }

    /** How many NFL games are loaded for the season (0 means the schedule hasn't been loaded yet). */
    public int scoreboardRowCount(int season) {
        Integer n = jdbc.queryForObject(sqlLoader.load("/fantasy/season/scoreboardRowCount.sql"), Integer.class, season);
        return n == null ? 0 : n;
    }

    /** The first NFL week of the season in which no game has started, or empty if every week has begun. */
    public Optional<Integer> firstUnstartedWeek(int season) {
        Integer week = jdbc.queryForObject(sqlLoader.load("/fantasy/season/firstUnstartedWeek.sql"), Integer.class, season);
        return Optional.ofNullable(week);
    }

    /** Ids of the league's teams in a fixed order. */
    public List<UUID> teamIds(Long leagueId) {
        return jdbc.queryForList(sqlLoader.load("/fantasy/season/teamIds.sql"), UUID.class, leagueId);
    }

    /** Inserts one week of games and returns how many games were written. */
    public int insertWeek(Long leagueId, int season, int week, List<ScheduleBuilder.Pairing> games) {
        Long scheduleId = jdbc.queryForObject(sqlLoader.load("/fantasy/season/insertScheduleWeek.sql"),
                Long.class, leagueId, season, week);
        String insert = sqlLoader.load("/fantasy/season/insertMatchup.sql");
        AtomicInteger written = new AtomicInteger();
        for (ScheduleBuilder.Pairing g : games) {
            written.addAndGet(jdbc.update(insert, scheduleId, g.home(), g.away()));
        }
        return written.get();
    }

    /**
     * Replaces the team's lineup for the week with a copy of its current roster and starter flags. Run in the same
     * transaction as the change to fantasy_rosters.is_starter, so the two never disagree.
     */
    public void snapshotLineup(UUID teamId, int season, int week) {
        jdbc.update(sqlLoader.load("/fantasy/season/deleteLineupWeek.sql"), teamId, season, week);
        jdbc.update(sqlLoader.load("/fantasy/season/snapshotLineup.sql"), season, week, teamId);
    }

    /** First and last scheduled week of the league's season; both empty when nothing is scheduled. */
    public Optional<int[]> scheduleBounds(Long leagueId, int season) {
        return jdbc.query(sqlLoader.load("/fantasy/season/scheduleBounds.sql"), (rs, i) -> {
            Integer first = rs.getObject("first_week", Integer.class);
            Integer last = rs.getObject("last_week", Integer.class);
            return first == null ? null : new int[]{first, last};
        }, leagueId, season).stream().filter(java.util.Objects::nonNull).findFirst();
    }

    /** One row of a team's lineup for a week: the asset and whether it starts. */
    public record LineupRow(UUID playerId, UUID defId, boolean starter) {}

    /** The team's lineup rows for the week (empty if none were written). */
    public List<LineupRow> weeklyLineup(UUID teamId, int season, int week) {
        return jdbc.query(sqlLoader.load("/fantasy/season/weeklyLineup.sql"), (rs, i) -> new LineupRow(
                rs.getObject("player_id", UUID.class), rs.getObject("def_id", UUID.class), rs.getBoolean("is_starter")),
                teamId, season, week);
    }

    public List<MatchupDto> findMatchups(Long leagueId, int season, int week) {
        return jdbc.query(sqlLoader.load("/fantasy/season/findMatchups.sql"), MatchupDto.ROW_MAPPER, leagueId, season, week);
    }

    /** The league's standings, already ranked. */
    public List<StandingDto> findStandings(Long leagueId) {
        AtomicInteger rank = new AtomicInteger();
        return jdbc.query(sqlLoader.load("/fantasy/season/findStandings.sql"), (rs, i) -> new StandingDto(
                rank.incrementAndGet(),
                rs.getObject("user_team_id", UUID.class),
                rs.getString("team_name"),
                rs.getInt("wins"),
                rs.getInt("losses"),
                rs.getInt("ties"),
                orZero(rs.getBigDecimal("tot_points")),
                orZero(rs.getBigDecimal("points_against"))), leagueId);
    }

    private static BigDecimal orZero(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }
}
