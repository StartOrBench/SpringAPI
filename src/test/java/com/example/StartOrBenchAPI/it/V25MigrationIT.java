package com.example.StartOrBenchAPI.it;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** V25 against a real Postgres: backfill from draft state, defaults for old rows, and the new constraints. */
class V25MigrationIT extends PostgresIT {

    private static long soNoDraft;
    private static long soNotStarted;
    private static long soInProgress;
    private static long soCompleted;
    private static long imported;
    private static UUID team;

    @BeforeAll
    static void migrateAroundV25() {
        openSchema();
        migrate("24");

        soNoDraft = league("SOB", -1);
        soNotStarted = league("SOB", -2);
        soInProgress = league("SOB", -3);
        soCompleted = league("SOB", -4);
        imported = league("sleeper", -5);
        draft(soNotStarted, "NOT_STARTED");
        draft(soInProgress, "IN_PROGRESS");
        draft(soCompleted, "COMPLETED");
        team = jdbc.queryForObject("""
                insert into fantasy_team_info (league_id, provider_team_id, tot_points, wins, losses, team_name, owner_name)
                values (?, 1, 12.5, 1, 0, 'T', 'o') returning user_team_id""", UUID.class, soCompleted);

        migrate("latest");
    }

    @AfterAll
    static void cleanUp() {
        dropSchema();
    }

    private static long league(String provider, int externalId) {
        return jdbc.queryForObject("""
                insert into fantasy_leagues (external_id, provider, season, league_name, visibility, join_policy,
                                             roster_size, num_teams, league_rules)
                values (?, ?, 2026, 'it', 'PRIVATE', 'OPEN', 15, 4, '{}'::jsonb) returning league_id""",
                Long.class, externalId, provider);
    }

    private static void draft(long leagueId, String status) {
        jdbc.update("insert into drafts (league_id, draft_type, status, rounds) values (?, 'SNAKE', ?, 15)",
                leagueId, status);
    }

    /** nfl_player_info.player_id must exist in nfl_player_id_link. */
    private static UUID newPlayer() {
        UUID id = jdbc.queryForObject("insert into nfl_player_id_link default values returning player_id", UUID.class);
        jdbc.update("insert into nfl_player_info (player_id) values (?)", id);
        return id;
    }

    private static String status(long leagueId) {
        return jdbc.queryForObject("select status from fantasy_leagues where league_id = ?", String.class, leagueId);
    }

    @Test
    void backfillsNativeLeaguesFromDraftState() {
        assertThat(status(soNoDraft)).isEqualTo("PRE_DRAFT");
        assertThat(status(soNotStarted)).isEqualTo("PRE_DRAFT");
        assertThat(status(soInProgress)).isEqualTo("DRAFTING");
        assertThat(status(soCompleted)).isEqualTo("DRAFT_COMPLETE");
    }

    @Test
    void leavesImportedLeaguesWithoutAStatus() {
        assertThat(status(imported)).isNull();
    }

    @Test
    void oldTeamRowsGetZeroTiesAndPointsAgainst() {
        Map<String, Object> row = jdbc.queryForMap(
                "select ties, points_against, tot_points from fantasy_team_info where user_team_id = ?", team);
        assertThat(((Number) row.get("ties")).intValue()).isZero();
        assertThat(((Number) row.get("points_against")).doubleValue()).isZero();
        assertThat(((Number) row.get("tot_points")).doubleValue()).isEqualTo(12.5);
    }

    @Test
    void rejectsAnUnknownLeagueStatusAndOutOfRangeWeeks() {
        assertThatThrownBy(() -> jdbc.update("update fantasy_leagues set status = 'BOGUS' where league_id = ?", soNoDraft))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("update fantasy_leagues set num_weeks = 19 where league_id = ?", soNoDraft))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("update fantasy_leagues set start_week = 0 where league_id = ?", soNoDraft))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void aTeamCannotAppearTwiceInOneScheduleWeek() {
        long scheduleId = jdbc.queryForObject(
                "insert into fantasy_league_schedule (league_id, season, week) values (?, 2026, 1) returning schedule_id",
                Long.class, soCompleted);
        UUID other = jdbc.queryForObject("""
                insert into fantasy_team_info (league_id, provider_team_id, tot_points, wins, losses, team_name, owner_name)
                values (?, 2, 0, 0, 0, 'U', 'p') returning user_team_id""", UUID.class, soCompleted);
        jdbc.update("insert into schedule_matchups (schedule_id, home, away) values (?, ?, ?)", scheduleId, team, other);

        assertThatThrownBy(() -> jdbc.update("insert into schedule_matchups (schedule_id, home, away) values (?, ?, ?)",
                scheduleId, team, null)).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("insert into schedule_matchups (schedule_id, home, away) values (?, ?, ?)",
                scheduleId, null, team)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void weeklyLineupRowsHoldExactlyOneAssetOncePerTeamWeek() {
        UUID player = newPlayer();

        jdbc.update("insert into fantasy_lineup_weekly (team_id, season, week, player_id, is_starter) values (?, 2026, 5, ?, true)",
                team, player);

        // the same player twice in one team-week
        assertThatThrownBy(() -> jdbc.update(
                "insert into fantasy_lineup_weekly (team_id, season, week, player_id, is_starter) values (?, 2026, 5, ?, false)",
                team, player)).isInstanceOf(DataIntegrityViolationException.class);
        // neither asset
        assertThatThrownBy(() -> jdbc.update(
                "insert into fantasy_lineup_weekly (team_id, season, week, is_starter) values (?, 2026, 5, false)", team))
                .isInstanceOf(DataIntegrityViolationException.class);
        // a week outside the NFL regular season
        assertThatThrownBy(() -> jdbc.update(
                "insert into fantasy_lineup_weekly (team_id, season, week, player_id, is_starter) values (?, 2026, 19, ?, false)",
                team, player)).isInstanceOf(DataIntegrityViolationException.class);
        // same player, different week is fine
        jdbc.update("insert into fantasy_lineup_weekly (team_id, season, week, player_id, is_starter) values (?, 2026, 6, ?, false)",
                team, player);
    }

    @Test
    void weeklyLineupRowsGoWhenTheirLeagueIsDeleted() {
        long doomed = league("SOB", -50);
        UUID doomedTeam = jdbc.queryForObject("""
                insert into fantasy_team_info (league_id, provider_team_id, tot_points, wins, losses, team_name, owner_name)
                values (?, 1, 0, 0, 0, 'D', 'q') returning user_team_id""", UUID.class, doomed);
        UUID player = newPlayer();
        jdbc.update("insert into fantasy_lineup_weekly (team_id, season, week, player_id, is_starter) values (?, 2026, 1, ?, true)",
                doomedTeam, player);

        jdbc.update("delete from fantasy_leagues where league_id = ?", doomed);

        List<Map<String, Object>> left = jdbc.queryForList("select 1 from fantasy_lineup_weekly where team_id = ?", doomedTeam);
        assertThat(left).isEmpty();
    }
}
