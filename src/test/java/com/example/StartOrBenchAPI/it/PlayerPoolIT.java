package com.example.StartOrBenchAPI.it;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.rosters.FantasyRosterRepository;
import com.example.StartOrBenchAPI.fantasy.rosters.dto.RosteredAssetDto;
import com.example.StartOrBenchAPI.nflplayers.NflPlayerRepository;
import com.example.StartOrBenchAPI.nflplayers.dto.NflPlayerDto;
import com.example.StartOrBenchAPI.nflplayers.dto.NflPlayerSummaryDto;
import com.example.StartOrBenchAPI.stats.season.NflPlayerSeasonStatsRepository;
import com.example.StartOrBenchAPI.stats.season.dto.SeasonFantasySummaryDto;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The Players page's reads against a real Postgres. Search, findById and seasonFantasySummaries share one scoring:
 * current regular season, PPR, kickers computed from FG/PAT (nflverse stores 0 for them), IDP left out of the
 * lists. findAssetsByLeagueId returns one league's rosters only.
 */
class PlayerPoolIT extends PostgresIT {

    private static NflPlayerSeasonStatsRepository statsRepo;
    private static NflPlayerRepository playerRepo;
    private static FantasyRosterRepository rosterRepo;

    private static UUID qb;
    private static UUID kicker;
    private static UUID linebacker;
    private static UUID defKc;
    private static long league;
    private static long otherLeague;
    private static UUID mine;
    private static UUID theirs;
    private static UUID elsewhere;

    @BeforeAll
    static void seed() {
        openSchema();
        migrate("latest");
        NamedParameterJdbcTemplate namedJdbc = new NamedParameterJdbcTemplate(dataSource);
        statsRepo = new NflPlayerSeasonStatsRepository(jdbc, namedJdbc, new SqlLoader());
        playerRepo = new NflPlayerRepository(jdbc, new SqlLoader(), namedJdbc);
        rosterRepo = new FantasyRosterRepository(jdbc, new SqlLoader(), namedJdbc);

        for (String key : List.of("KC", "BUF")) {
            jdbc.update("""
                    insert into nfl_team_info (team_key, city, nickname, full_name, conference, division, bye_week,
                                               off_scheme, def_scheme, color1, color2, logo_url, wordmark_url)
                    values (?, 'c', 'n', ?, 'X', 'Y', 99, 'o', 'd', '#000', '#fff', 'l', 'w')""", key, key);
            jdbc.update("insert into nfl_defenses (team_abbr) values (?)", key);
        }
        defKc = jdbc.queryForObject("select def_id from nfl_defenses where team_abbr = 'KC'", UUID.class);

        qb = player("QB");
        kicker = player("K");
        linebacker = player("LB");

        // 2026 is the current season (the latest REG one). Week 2 is its last REG week, so it's "last week";
        // the postseason row and the 2025 row must not count.
        jdbc.update("""
                insert into nfl_player_weekly_stats (player_id, season, week, season_type, fantasy_points, fantasy_points_ppr)
                values (?, 2026, 1, 'REG', 20, 30), (?, 2026, 2, 'REG', 40, 46.48),
                       (?, 2026, 19, 'POST', 50, 50), (?, 2025, 18, 'REG', 99, 99),
                       (?, 2026, 1, 'REG', 9, 9)""", qb, qb, qb, qb, linebacker);
        // week 1 only: FG 20-29 (3) + 30-39 (3) + 40-49 (4) + 50-59 (5) + 3 PAT - 1 miss = 17, though nflverse says 0
        jdbc.update("""
                insert into nfl_player_weekly_stats (player_id, season, week, season_type, fantasy_points, fantasy_points_ppr,
                                                     fg_made_20_29, fg_made_30_39, fg_made_40_49, fg_made_50_59,
                                                     pat_made, fg_missed)
                values (?, 2026, 1, 'REG', 0, 0, 1, 1, 1, 1, 3, 1)""", kicker);
        // projected uses the latest projected week
        jdbc.update("""
                insert into nfl_player_projected_stats (player_id, season, week, proj_points)
                values (?, 2026, 2, 20), (?, 2026, 3, 30.1)""", qb, qb);
        jdbc.update("""
                insert into nfl_defense_weekly_stats (def_id, season, week, fantasy_points_ppr)
                values (?, 2026, 1, 10), (?, 2026, 2, 15), (?, 2025, 18, 99)""", defKc, defKc, defKc);

        league = league(-1);
        otherLeague = league(-2);
        mine = team(league, 1);
        theirs = team(league, 2);
        elsewhere = team(otherLeague, 1);
        jdbc.update("insert into fantasy_rosters (roster_id, player_id, is_starter) values (?, ?, true)", mine, qb);
        jdbc.update("insert into fantasy_rosters (roster_id, def_id, is_starter) values (?, ?, false)", theirs, defKc);
        jdbc.update("insert into fantasy_rosters (roster_id, player_id, is_starter) values (?, ?, true)", elsewhere, kicker);

        // A superseded injury_id for the QB (older updated_at) plus the current one: only the
        // latter should surface, proving the "latest row per player" pick in the summary SQL.
        jdbc.update("""
                insert into nfl_player_injuries (injury_id, player_id, status, updated_at)
                values (1, ?, 'Out', now() - interval '1 day')""", qb);
        jdbc.update("""
                insert into nfl_player_injuries (injury_id, player_id, status, updated_at)
                values (2, ?, 'Questionable', now())""", qb);
    }

    @AfterAll
    static void cleanUp() {
        dropSchema();
    }

    private static UUID player(String position) {
        UUID id = jdbc.queryForObject("insert into nfl_player_id_link default values returning player_id", UUID.class);
        jdbc.update("insert into nfl_player_info (player_id, team_key, position, active, full_name) values (?, 'KC', ?, true, ?)",
                id, position, position + " KC");
        return id;
    }

    private static long league(int externalId) {
        return jdbc.queryForObject("""
                insert into fantasy_leagues (external_id, provider, season, league_name, visibility, join_policy,
                                             roster_size, num_teams, league_rules)
                values (?, 'sleeper', 2026, 'it', 'PRIVATE', 'OPEN', 15, 4, '{}'::jsonb) returning league_id""",
                Long.class, externalId);
    }

    private static UUID team(long leagueId, int providerTeamId) {
        return jdbc.queryForObject("""
                insert into fantasy_team_info (league_id, provider_team_id, tot_points, wins, losses, team_name, owner_name)
                values (?, ?, 0, 0, 0, 'T', 'o') returning user_team_id""", UUID.class, leagueId, providerTeamId);
    }

    @Test
    void summariesCoverCurrentRegularSeasonPlayersAndDefenses() {
        List<SeasonFantasySummaryDto> rows = statsRepo.seasonFantasySummaries();
        Map<UUID, SeasonFantasySummaryDto> byPlayer = rows.stream().filter(r -> r.playerId() != null)
                .collect(Collectors.toMap(SeasonFantasySummaryDto::playerId, Function.identity()));
        Map<UUID, SeasonFantasySummaryDto> byDef = rows.stream().filter(r -> r.defId() != null)
                .collect(Collectors.toMap(SeasonFantasySummaryDto::defId, Function.identity()));

        assertThat(byPlayer).containsOnlyKeys(qb, kicker);   // the linebacker is IDP
        SeasonFantasySummaryDto q = byPlayer.get(qb);
        assertThat(q.avgFantasyPoints()).isEqualByComparingTo("38.24");
        assertThat(q.totalFantasyPoints()).isEqualByComparingTo("76.48");
        assertThat(q.projectedPoints()).isEqualByComparingTo("30.1");
        assertThat(q.previousWeekPoints()).isEqualByComparingTo("46.48");
        SeasonFantasySummaryDto k = byPlayer.get(kicker);
        assertThat(k.totalFantasyPoints()).isEqualByComparingTo("17");
        assertThat(k.previousWeekPoints()).isNull();    // no week 2 row

        assertThat(byDef).containsOnlyKeys(defKc);
        SeasonFantasySummaryDto d = byDef.get(defKc);
        assertThat(d.avgFantasyPoints()).isEqualByComparingTo("12.5");
        assertThat(d.totalFantasyPoints()).isEqualByComparingTo("25");
        assertThat(d.previousWeekPoints()).isEqualByComparingTo("15");
        assertThat(d.projectedPoints()).isNull();
    }

    @Test
    void searchUsesTheSameScoring_andLeavesOutDefensivePlayers() {
        List<NflPlayerSummaryDto> results = playerRepo.searchByName("kc");

        assertThat(results).extracting(NflPlayerSummaryDto::id).containsExactly(kicker, qb);   // by name: "K KC", "QB KC"
        assertThat(results.get(0).totalFantasyPoints()).isEqualByComparingTo("17");
        assertThat(results.get(0).injuryStatus()).isNull();   // no injury row for the kicker
        assertThat(results.get(1).avgFantasyPoints()).isEqualByComparingTo("38.24");
        assertThat(results.get(1).previousWeekPoints()).isEqualByComparingTo("46.48");
        assertThat(results.get(1).injuryStatus()).isEqualTo("Questionable");   // the superseded "Out" row must not win
    }

    @Test
    void findByIdUsesTheSameScoring() {
        assertThat(playerRepo.findById(kicker, null)).hasValueSatisfying(k -> {
            assertThat(k.totalFantasyPoints()).isEqualByComparingTo("17");
            assertThat(k.avgFantasyPoints()).isEqualByComparingTo("17");
            assertThat(k.injuryStatus()).isNull();
        });
        assertThat(playerRepo.findById(qb, null)).hasValueSatisfying(q -> {
            assertThat(q.projectedPoints()).isEqualByComparingTo("30.1");
            assertThat(q.injuryStatus()).isEqualTo("Questionable");
        });
    }

    @Test
    void findByIdCanPinProjectionToAnExplicitWeek() {
        // Week 3 has the latest projection (30.1, asserted above), but a caller summing a
        // matchup's starters for week 2 (e.g. findMatchups.sql) needs week 2's own number (20),
        // not whatever the latest loaded projection week happens to be.
        assertThat(playerRepo.findById(qb, 2)).hasValueSatisfying(q ->
                assertThat(q.projectedPoints()).isEqualByComparingTo("20"));
    }

    @Test
    void activePlayerReadsCarryTheSameInjuryStatus() {
        Map<UUID, NflPlayerDto> byId = playerRepo.getActivePlayers().stream()
                .collect(Collectors.toMap(NflPlayerDto::playerId, Function.identity()));

        assertThat(byId.get(qb).injuryStatus()).isEqualTo("Questionable");
        assertThat(byId.get(kicker).injuryStatus()).isNull();

        assertThat(playerRepo.getActiveByPosition("QB")).extracting(NflPlayerDto::injuryStatus)
                .containsExactly("Questionable");
        assertThat(playerRepo.findByName("QB KC")).extracting(NflPlayerDto::injuryStatus)
                .containsExactly("Questionable");
    }

    @Test
    void rosteredAssetsAreOnlyThatLeagues() {
        List<RosteredAssetDto> assets = rosterRepo.findAssetsByLeagueId(league);

        assertThat(assets).containsExactlyInAnyOrder(
                new RosteredAssetDto(qb, null, mine),
                new RosteredAssetDto(null, defKc, theirs));
        assertThat(rosterRepo.findAssetsByLeagueId(otherLeague)).extracting(RosteredAssetDto::playerId).containsExactly(kicker);
    }
}
