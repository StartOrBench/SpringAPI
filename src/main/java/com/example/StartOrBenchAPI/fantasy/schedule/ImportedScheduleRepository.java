package com.example.StartOrBenchAPI.fantasy.schedule;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.schedule.dto.MatchupUpdateDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Data access for imported (Sleeper/ESPN) league schedules: weekly pairings and their points. */
@Repository
public class ImportedScheduleRepository {
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate namedJdbc;
    private final SqlLoader sqlLoader;

    public ImportedScheduleRepository(JdbcTemplate jdbc, SqlLoader sqlLoader) {
        this.jdbc = jdbc;
        this.namedJdbc = new NamedParameterJdbcTemplate(jdbc);
        this.sqlLoader = sqlLoader;
    }

    /** One stored game of a schedule week. */
    public record Pairing(long matchupId, UUID home, UUID away) {}

    /** The league's provider, or empty if there is no such league. */
    public Optional<String> findProvider(Long leagueId) {
        return jdbc.queryForList(sqlLoader.load("/fantasy/schedule/findProvider.sql"), String.class, leagueId)
                .stream().findFirst();
    }

    public Set<UUID> teamIds(Long leagueId) {
        return new HashSet<>(jdbc.queryForList(sqlLoader.load("/fantasy/schedule/teamIds.sql"), UUID.class, leagueId));
    }

    /** The week's schedule_id, creating the week if it isn't there yet. */
    public long upsertScheduleWeek(Long leagueId, int season, int week) {
        return jdbc.queryForObject(sqlLoader.load("/fantasy/schedule/upsertScheduleWeek.sql"), Long.class,
                leagueId, season, week);
    }

    public List<Pairing> findPairings(long scheduleId) {
        return jdbc.query(sqlLoader.load("/fantasy/schedule/findPairings.sql"), (rs, i) -> new Pairing(
                rs.getLong("matchup_id"), rs.getObject("home", UUID.class), rs.getObject("away", UUID.class)),
                scheduleId);
    }

    public void deleteMatchup(long matchupId) {
        jdbc.update(sqlLoader.load("/fantasy/schedule/deleteMatchup.sql"), matchupId);
    }

    public void insertPairing(long scheduleId, UUID home, UUID away) {
        jdbc.update(sqlLoader.load("/fantasy/schedule/insertPairing.sql"), scheduleId, home, away);
    }

    /** (week, home) -> matchup_id for every stored game of the league's season. */
    public Map<WeekHome, Long> findMatchupIds(Long leagueId, int season) {
        Map<WeekHome, Long> ids = new HashMap<>();
        jdbc.query(sqlLoader.load("/fantasy/schedule/findMatchupIds.sql"), (rs, i) -> Map.entry(
                        new WeekHome(rs.getInt("week"), rs.getObject("home", UUID.class)), rs.getLong("matchup_id")),
                        leagueId, season)
                .forEach(e -> ids.put(e.getKey(), e.getValue()));
        return ids;
    }

    /** A game's key within a league season. */
    public record WeekHome(int week, UUID home) {}

    /** Returns the number of matchups updated; an unknown or native league's matchup updates none. */
    public int updateMatchups(List<MatchupUpdateDto> rows) {
        SqlParameterSource[] batch = rows.stream().map(
                r -> new MapSqlParameterSource()
                        .addValue("matchupId", r.matchupId())
                        .addValue("homePoints", r.homePoints())
                        .addValue("awayPoints", r.awayPoints())
                        .addValue("result", r.result()))
                .toArray(SqlParameterSource[]::new);
        return Arrays.stream(namedJdbc.batchUpdate(sqlLoader.load("/fantasy/schedule/updateMatchup.sql"), batch))
                .filter(n -> n > 0).sum();
    }
}
