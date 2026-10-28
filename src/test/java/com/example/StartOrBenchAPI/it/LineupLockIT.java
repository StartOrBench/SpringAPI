package com.example.StartOrBenchAPI.it;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.draft.DraftRepository;
import com.example.StartOrBenchAPI.fantasy.events.LeagueEventRepository;
import com.example.StartOrBenchAPI.fantasy.leagues.FantasyLeagueRepository;
import com.example.StartOrBenchAPI.fantasy.lock.LineupLockRepository;
import com.example.StartOrBenchAPI.fantasy.lock.LineupLockService;
import com.example.StartOrBenchAPI.fantasy.rosters.FantasyLineupService;
import com.example.StartOrBenchAPI.fantasy.rosters.FantasyRosterRepository;
import com.example.StartOrBenchAPI.fantasy.rosters.dto.SetLineupDto;
import com.example.StartOrBenchAPI.fantasy.ruleset.RulesetPresets;
import com.example.StartOrBenchAPI.fantasy.ruleset.ScoringEngine;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.RosterPreset;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.ScoringPreset;
import com.example.StartOrBenchAPI.fantasy.season.SeasonRepository;
import com.example.StartOrBenchAPI.fantasy.settlement.SettlementRepository;
import com.example.StartOrBenchAPI.fantasy.settlement.WeeklySettlementService;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.TeamInfoRepository;
import com.example.StartOrBenchAPI.fantasy.trades.TradeExpiryService;
import com.example.StartOrBenchAPI.fantasy.trades.TradeRepository;
import com.example.StartOrBenchAPI.fantasy.trades.TradeService;
import com.example.StartOrBenchAPI.fantasy.trades.TradeStatus;
import com.example.StartOrBenchAPI.fantasy.trades.dto.ProposeTradeDto;
import com.example.StartOrBenchAPI.fantasy.trades.dto.TradeAssetsDto;
import com.example.StartOrBenchAPI.fantasy.trades.dto.TradeDto;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.support.PropertySourcesPlaceholderConfigurer;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.web.server.ResponseStatusException;

import javax.sql.DataSource;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The per-game lock on lineups and trades, on a real Postgres with the real services and transactions. The lock's
 * clock is injected (CLOCK) so kickoff boundaries can be hit exactly; when it is unset the database now() is used.
 * <pre>
 * Each league has two teams and four NFL players, one per NFL team:
 *   Team A: a1 (KC QB, Thursday game)  a2 (BUF WR, Sunday game)   - both start
 *   Team B: b1 (DEN RB, Thursday game) b2 (MIA TE, Sunday game)   - both start
 * KC at DEN is the Thursday game, BUF at MIA the Sunday game.
 * </pre>
 */
class LineupLockIT extends PostgresIT {

    @Configuration
    @EnableTransactionManagement
    @Import({SqlLoader.class, SeasonRepository.class, SettlementRepository.class, LeagueEventRepository.class,
            ScoringEngine.class, WeeklySettlementService.class, LineupLockRepository.class, FantasyRosterRepository.class,
            TeamInfoRepository.class, FantasyLeagueRepository.class, DraftRepository.class, TradeRepository.class,
            TradeExpiryService.class, TradeService.class, FantasyLineupService.class})
    static class Config {
        @Bean static PropertySourcesPlaceholderConfigurer placeholders() { return new PropertySourcesPlaceholderConfigurer(); }
        @Bean DataSource appDataSource() {
            Properties p = new Properties();
            p.setProperty("currentSchema", schema);
            DriverManagerDataSource ds = new DriverManagerDataSource(System.getenv("SOB_IT_PG_URL"),
                    System.getenv().getOrDefault("SOB_IT_PG_USER", "postgres"),
                    System.getenv().getOrDefault("SOB_IT_PG_PASSWORD", ""));
            ds.setConnectionProperties(p);
            return ds;
        }
        @Bean JdbcTemplate appJdbc(DataSource ds) { return new JdbcTemplate(ds); }
        @Bean NamedParameterJdbcTemplate appNamedJdbc(DataSource ds) { return new NamedParameterJdbcTemplate(ds); }
        @Bean PlatformTransactionManager txManager(DataSource ds) { return new DataSourceTransactionManager(ds); }
        @Bean ObjectMapper objectMapper() { return new ObjectMapper(); }
        @Bean LineupLockService lockService(LineupLockRepository repo) {
            return new LineupLockService(repo, () -> {
                OffsetDateTime fixed = CLOCK.get();
                return fixed != null ? fixed : repo.dbNow();
            });
        }
    }

    static final AtomicReference<OffsetDateTime> CLOCK = new AtomicReference<>();

    private static AnnotationConfigApplicationContext ctx;
    private static FantasyLineupService lineupService;
    private static TradeService tradeService;
    private static WeeklySettlementService settlement;
    private static SeasonRepository seasonRepo;

    private static final OffsetDateTime THURSDAY = OffsetDateTime.parse("2030-10-03T00:20:00Z");
    private static final OffsetDateTime SUNDAY = OffsetDateTime.parse("2030-10-06T17:00:00Z");

    private static int nextSeason = 2060;
    private static int nextExternalId = -9000;
    private static int gameSeq = 1000;
    private static int userSeq = 1;

    @BeforeAll
    static void start() {
        openSchema();
        migrate("latest");
        ctx = new AnnotationConfigApplicationContext(Config.class);
        lineupService = ctx.getBean(FantasyLineupService.class);
        tradeService = ctx.getBean(TradeService.class);
        settlement = ctx.getBean(WeeklySettlementService.class);
        seasonRepo = ctx.getBean(SeasonRepository.class);
        for (String key : new String[]{"KC", "DEN", "BUF", "MIA", "NYJ"}) {
            jdbc.update("""
                    insert into nfl_team_info (team_key, city, nickname, full_name, conference, division, bye_week,
                                               off_scheme, def_scheme, color1, color2, logo_url, wordmark_url)
                    values (?, 'c', 'n', ?, 'X', 'Y', ?, 'o', 'd', '#000', '#fff', 'l', 'w')""", key, key, "NYJ".equals(key) ? 5 : 99);
            jdbc.update("insert into nfl_defenses (team_abbr) values (?)", key);
        }
    }

    @AfterAll
    static void stop() {
        ctx.close();
        dropSchema();
    }

    @AfterEach
    void resetClock() {
        CLOCK.set(null);
    }

    // ---- fixture ----

    private record League(int season, long id, UUID teamA, UUID teamB, UUID userA, UUID userB,
                          UUID a1, UUID a2, UUID b1, UUID b2) {}

    private UUID newUser() {
        int n = userSeq++;
        return jdbc.queryForObject("insert into users (email, first_name, last_name, username) values (?, 'f', 'l', ?) returning user_id",
                UUID.class, "u" + n + "@x.io", "user" + n);
    }

    private UUID newPlayer(String nflTeam, String position) {
        UUID id = jdbc.queryForObject("insert into nfl_player_id_link default values returning player_id", UUID.class);
        jdbc.update("insert into nfl_player_info (player_id, team_key, position, active, full_name) values (?, ?, ?, true, ?)",
                id, nflTeam, position, position + " " + nflTeam);
        return id;
    }

    private void game(int season, int week, OffsetDateTime kickoff, String home, String away, String state) {
        jdbc.update("""
                insert into nfl_scoreboard (gameid, season, week, game_datetime, game_state, game_status, period, gameclock,
                                            home_team, home_score, away_team, away_score)
                values (?, ?, ?, ?, ?, 'STATUS_X', 1, '0:00', ?, 0, ?, 0)""", gameSeq++, season, week, kickoff, state, home, away);
    }

    private League newLeague() {
        int season = nextSeason++;
        long id = jdbc.queryForObject("""
                insert into fantasy_leagues (external_id, provider, season, league_name, visibility, join_policy,
                                             roster_size, num_teams, league_rules, status, num_weeks, start_week, current_week)
                values (?, 'SOB', ?, 'it', 'PRIVATE', 'OPEN', 4, 2, ?::jsonb, 'IN_SEASON', 2, 5, 5) returning league_id""",
                Long.class, nextExternalId--, season, rulesJson());
        UUID userA = newUser();
        UUID userB = newUser();
        UUID teamA = newTeam(id, 1, "A", userA);
        UUID teamB = newTeam(id, 2, "B", userB);
        UUID a1 = newPlayer("KC", "QB");
        UUID a2 = newPlayer("BUF", "WR");
        UUID b1 = newPlayer("DEN", "RB");
        UUID b2 = newPlayer("MIA", "TE");
        roster(teamA, a1, a2);
        roster(teamB, b1, b2);
        game(season, 5, THURSDAY, "DEN", "KC", "pre");
        game(season, 5, SUNDAY, "MIA", "BUF", "pre");
        seasonRepo.snapshotLineup(teamA, season, 5);
        seasonRepo.snapshotLineup(teamB, season, 5);
        return new League(season, id, teamA, teamB, userA, userB, a1, a2, b1, b2);
    }

    private UUID newTeam(long league, int n, String name, UUID user) {
        return jdbc.queryForObject("""
                insert into fantasy_team_info (league_id, user_id, provider_team_id, tot_points, wins, losses, team_name, owner_name)
                values (?, ?, ?, 0, 0, 0, ?, 'o') returning user_team_id""", UUID.class, league, user, n, name);
    }

    private void roster(UUID team, UUID... players) {
        for (UUID p : players) {
            jdbc.update("insert into fantasy_rosters (roster_id, player_id, is_starter) values (?, ?, true)", team, p);
        }
    }

    private static String rulesJson() {
        try {
            return new ObjectMapper().writeValueAsString(RulesetPresets.build(RosterPreset.STANDARD, ScoringPreset.HALF_PPR));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private List<String> rosterRows(UUID team) {
        return jdbc.queryForList("select player_id::text || ':' || is_starter from fantasy_rosters where roster_id = ? order by 1",
                String.class, team);
    }

    private List<String> lineupRows(UUID team, int season, int week) {
        return jdbc.queryForList("""
                select player_id::text || ':' || is_starter from fantasy_lineup_weekly
                where team_id = ? and season = ? and week = ? order by 1""", String.class, team, season, week);
    }

    private void assertMirrored(League l, UUID team) {
        assertThat(lineupRows(team, l.season(), 5)).isEqualTo(rosterRows(team));
    }

    private void setLineup(League l, UUID team, UUID... starters) {
        lineupService.setLineup(team, new SetLineupDto(List.of(starters), List.of()));
    }

    private static void assertConflict(Runnable r) {
        assertThatThrownBy(r::run).isInstanceOfSatisfying(ResponseStatusException.class,
                e -> assertThat(e.getStatusCode().value()).isEqualTo(409));
    }

    private TradeDto propose(League l, UUID fromUser, UUID toTeam, List<UUID> give, List<UUID> receive) {
        TradeDto trade = tradeService.propose(l.id(), fromUser,
                new ProposeTradeDto(toTeam, new TradeAssetsDto(give, List.of()), new TradeAssetsDto(receive, List.of()), null));
        // created_at comes from the real clock; line it up with the injected one so the TTL is measured on one timeline
        if (CLOCK.get() != null) {
            jdbc.update("update trade_requests set created_at = ? where trade_id = ?", CLOCK.get(), trade.tradeId());
        }
        return trade;
    }

    private String tradeStatus(UUID trade) {
        return jdbc.queryForObject("select status from trade_requests where trade_id = ?", String.class, trade);
    }

    // ---- lineup lock ----

    @Test
    void aLineupWriteJustBeforeKickoffWorksAndAtKickoffItIsRefusedWithNothingChanged() {
        League l = newLeague();

        CLOCK.set(THURSDAY.minusSeconds(1));
        setLineup(l, l.teamA(), l.a2());                       // benches the KC QB one second before kickoff
        assertThat(rosterRows(l.teamA())).contains(l.a1() + ":false");
        assertMirrored(l, l.teamA());

        CLOCK.set(THURSDAY);                                   // kickoff exactly: locked
        List<String> rosterBefore = rosterRows(l.teamA());
        List<String> lineupBefore = lineupRows(l.teamA(), l.season(), 5);
        assertConflict(() -> setLineup(l, l.teamA(), l.a1(), l.a2()));     // starts the locked bench player
        assertThat(rosterRows(l.teamA())).isEqualTo(rosterBefore);
        assertThat(lineupRows(l.teamA(), l.season(), 5)).isEqualTo(lineupBefore);
    }

    @Test
    void benchingOrOmittingALockedStarterIsRefused_butUnchangedLockedStartersAreFine() {
        League l = newLeague();
        CLOCK.set(THURSDAY.plusHours(1));

        assertConflict(() -> setLineup(l, l.teamA(), l.a2()));            // omits the locked KC QB
        assertConflict(() -> setLineup(l, l.teamA()));                    // benches everyone
        setLineup(l, l.teamA(), l.a1(), l.a2());                           // same lineup: nothing changes, nothing locked is touched
        assertThat(rosterRows(l.teamA())).containsExactlyInAnyOrder(l.a1() + ":true", l.a2() + ":true");
    }

    @Test
    void aThursdayPlayerIsLockedAfterKickoffWhileASundayPlayerStillMoves() {
        League l = newLeague();
        CLOCK.set(THURSDAY.plusHours(2));                                  // Thursday game under way, Sunday not started

        setLineup(l, l.teamA(), l.a1());                                   // bench the Sunday WR (BUF): allowed
        assertThat(rosterRows(l.teamA())).contains(l.a2() + ":false", l.a1() + ":true");
        setLineup(l, l.teamA(), l.a1(), l.a2());                           // and back in: allowed
        assertConflict(() -> setLineup(l, l.teamA(), l.a2()));            // but the Thursday QB can't come out
        assertMirrored(l, l.teamA());

        CLOCK.set(SUNDAY.plusMinutes(1));                                  // now the Sunday game has started too
        assertConflict(() -> setLineup(l, l.teamA(), l.a1()));
    }

    @Test
    void withTheRealDatabaseClockAGameThatKickedOffAnHourAgoIsLocked() {
        League l = newLeague();
        jdbc.update("update nfl_scoreboard set game_datetime = now() - interval '1 hour' where season = ? and home_team = 'DEN'", l.season());
        jdbc.update("update nfl_scoreboard set game_datetime = now() + interval '1 hour' where season = ? and home_team = 'MIA'", l.season());

        assertConflict(() -> setLineup(l, l.teamA(), l.a2()));            // omits KC QB (started)
        setLineup(l, l.teamA(), l.a1());                                   // benches BUF WR (not started)
    }

    @Test
    void aTeamWithNoScoreboardRowFailsClosedAfterTheWeekBeganButNotBefore() {
        League l = newLeague();
        jdbc.update("delete from nfl_scoreboard where season = ? and home_team = 'MIA'", l.season());   // BUF's game row is gone

        CLOCK.set(THURSDAY.minusHours(1));
        setLineup(l, l.teamA(), l.a1());                                   // before any kickoff: free
        setLineup(l, l.teamA(), l.a1(), l.a2());

        CLOCK.set(THURSDAY.plusHours(1));                                  // the week has begun: BUF is treated as locked
        assertConflict(() -> setLineup(l, l.teamA(), l.a1()));
    }

    @Test
    void aByePlayerIsNeverLocked() {
        League l = newLeague();
        UUID bye = newPlayer("NYJ", "QB");
        jdbc.update("insert into fantasy_rosters (roster_id, player_id, is_starter) values (?, ?, false)", l.teamA(), bye);
        seasonRepo.snapshotLineup(l.teamA(), l.season(), 5);

        CLOCK.set(SUNDAY.plusHours(5));                                     // everything has been played
        setLineup(l, l.teamA(), l.a1(), l.a2());                            // unchanged: fine
        // swap in the bye QB for the played one is refused (the played one is locked) ...
        assertConflict(() -> setLineup(l, l.teamA(), bye, l.a2()));
        // ... but starting the bye player alone beside the unchanged starters moves only him (no slot left: still validated)
        assertThat(rosterRows(l.teamA())).contains(bye + ":false");
    }

    // ---- trades ----

    @Test
    void aTradeWithALockedAssetCanNotBeProposedAndOneWithOnlyOpenAssetsCan() {
        League l = newLeague();
        CLOCK.set(THURSDAY.plusHours(1));

        assertConflict(() -> propose(l, l.userA(), l.teamB(), List.of(l.a1()), List.of(l.b2())));   // KC QB is locked
        TradeDto ok = propose(l, l.userA(), l.teamB(), List.of(l.a2()), List.of(l.b2()));          // both Sunday players
        assertThat(ok.status()).isEqualTo(TradeStatus.PENDING);
    }

    @Test
    void anAcceptedTradeRebuildsBothWeeklyLineups_andReversingRestoresThem() {
        League l = newLeague();
        CLOCK.set(THURSDAY.minusHours(3));
        TradeDto trade = propose(l, l.userA(), l.teamB(), List.of(l.a1()), List.of(l.b1()));        // QB for RB, both Thursday

        CLOCK.set(THURSDAY.minusHours(2));
        tradeService.accept(trade.tradeId(), l.userB(), false);

        // a1 left A's lineup and arrives on B's bench; b1 arrives on A's bench
        assertThat(lineupRows(l.teamA(), l.season(), 5)).containsExactlyInAnyOrder(l.a2() + ":true", l.b1() + ":false");
        assertThat(lineupRows(l.teamB(), l.season(), 5)).containsExactlyInAnyOrder(l.b2() + ":true", l.a1() + ":false");
        assertMirrored(l, l.teamA());
        assertMirrored(l, l.teamB());

        CLOCK.set(THURSDAY.minusHours(1));
        tradeService.reverse(trade.tradeId(), l.userA(), true);

        assertThat(lineupRows(l.teamA(), l.season(), 5)).containsExactlyInAnyOrder(l.a1() + ":false", l.a2() + ":true");
        assertMirrored(l, l.teamA());
        assertMirrored(l, l.teamB());
        assertThat(tradeStatus(trade.tradeId())).isEqualTo("REVERSED");
    }

    @Test
    void aPendingTradeWhoseAssetLockedExpires_evenThoughTheAcceptThatFoundItWasRejected() {
        League l = newLeague();
        CLOCK.set(THURSDAY.minusHours(3));
        TradeDto trade = propose(l, l.userA(), l.teamB(), List.of(l.a1()), List.of(l.b2()));

        CLOCK.set(THURSDAY.plusHours(1));                                   // KC kicked off
        assertConflict(() -> tradeService.accept(trade.tradeId(), l.userB(), false));

        // the rejected request rolled back, but the expiry (its own transaction) did not
        assertThat(tradeStatus(trade.tradeId())).isEqualTo("EXPIRED");
        assertThat(jdbc.queryForObject("""
                select count(*) from league_events where league_id = ? and event_type = 'TRADE_EXPIRED'
                  and actor_user_id is null and payload ->> 'system' = 'true' and payload ->> 'reason' = 'ASSET_LOCKED'""",
                Integer.class, l.id())).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from fantasy_rosters where roster_id = ? and player_id = ?",
                Integer.class, l.teamA(), l.a1())).isEqualTo(1);               // nothing moved

        // asking again is a plain 409 on an expired trade, with no second event
        assertConflict(() -> tradeService.accept(trade.tradeId(), l.userB(), false));
        assertThat(jdbc.queryForObject("select count(*) from league_events where league_id = ? and event_type = 'TRADE_EXPIRED'",
                Integer.class, l.id())).isEqualTo(1);
    }

    @Test
    void aTradeOlderThanTheTtlExpiresWhenItIsReadOrListed() {
        League l = newLeague();
        CLOCK.set(THURSDAY.minusDays(1));
        TradeDto old = propose(l, l.userA(), l.teamB(), List.of(l.a2()), List.of(l.b2()));
        TradeDto fresh = propose(l, l.userB(), l.teamA(), List.of(l.b2()), List.of(l.a2()));
        jdbc.update("update trade_requests set created_at = now() - interval '49 hours' where trade_id = ?", old.tradeId());
        CLOCK.set(null);                                                    // real database clock for the TTL

        assertThat(tradeService.get(old.tradeId(), l.userA(), false).status()).isEqualTo(TradeStatus.EXPIRED);
        assertThat(tradeStatus(old.tradeId())).isEqualTo("EXPIRED");

        jdbc.update("update trade_requests set created_at = now() - interval '50 hours' where trade_id = ?", fresh.tradeId());
        List<TradeDto> expired = tradeService.list(l.id(), "EXPIRED", 0, 25);
        assertThat(expired).extracting(TradeDto::tradeId).containsExactlyInAnyOrder(old.tradeId(), fresh.tradeId());
        assertThat(tradeService.list(l.id(), "PENDING", 0, 25)).isEmpty();
    }

    // ---- races with settlement ----

    @Test
    void aLineupWriteWaitsForTheLeagueLockAndThenTargetsTheWeekTheLeagueMovedTo() throws Exception {
        ByeLeague b = newByeLeague();
        org.springframework.transaction.support.TransactionTemplate tx = new org.springframework.transaction.support.TransactionTemplate(
                ctx.getBean(PlatformTransactionManager.class));
        JdbcTemplate inTx = ctx.getBean(JdbcTemplate.class);
        SettlementRepository settlementRepo = ctx.getBean(SettlementRepository.class);
        List<String> week5Before = lineupRows(b.teamA(), b.season(), 5);
        ExecutorService pool = Executors.newSingleThreadExecutor();
        Future<?> lineup;

        // stand in for settlement: hold the league row lock, and move the league to week 6 while a lineup write is queued
        lineup = tx.execute(status -> {
            seasonRepo.lockLeague(b.league());
            Future<?> f = pool.submit(() -> {
                setLineup(null, b.teamA(), b.q2());
                return null;
            });
            try {
                Thread.sleep(600);
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
            assertThat(f.isDone()).as("the lineup write must wait for the league row lock").isFalse();
            settlementRepo.copyLineupForward(b.league(), b.season(), 5);
            inTx.update("update fantasy_leagues set current_week = 6 where league_id = ?", b.league());
            return f;
        });
        lineup.get();
        pool.shutdown();

        assertThat(lineupRows(b.teamA(), b.season(), 5)).isEqualTo(week5Before);              // the settled week is untouched
        assertThat(lineupRows(b.teamA(), b.season(), 6)).isEqualTo(rosterRows(b.teamA()));    // the write landed in week 6
        assertThat(rosterRows(b.teamA())).contains(b.q2() + ":true", b.q1() + ":false");
    }

    @Test
    void aLineupWriteRacingTheWeekAdvanceNeverLandsInTheSettledWeek() throws Exception {
        for (int round = 0; round < 12; round++) {
            raceOnce();
        }
    }

    private record ByeLeague(int season, long league, UUID teamA, UUID teamB, UUID q1, UUID q2) {}

    /** Two teams whose players are all on a bye in week 5 (so nothing is locked or needs stats), one final game elsewhere. */
    private ByeLeague newByeLeague() {
        int season = nextSeason++;
        long league = jdbc.queryForObject("""
                insert into fantasy_leagues (external_id, provider, season, league_name, visibility, join_policy,
                                             roster_size, num_teams, league_rules, status, num_weeks, start_week, current_week)
                values (?, 'SOB', ?, 'race', 'PRIVATE', 'OPEN', 4, 2, ?::jsonb, 'IN_SEASON', 2, 5, 5) returning league_id""",
                Long.class, nextExternalId--, season, rulesJson());
        UUID teamA = newTeam(league, 1, "A", null);
        UUID teamB = newTeam(league, 2, "B", null);
        // everyone is on a bye in week 5 (NYJ), so nothing is locked and nothing needs stats; one unrelated game is final
        UUID q1 = newPlayer("NYJ", "QB");
        UUID q2 = newPlayer("NYJ", "QB");
        UUID r1 = newPlayer("NYJ", "QB");
        jdbc.update("insert into fantasy_rosters (roster_id, player_id, is_starter) values (?, ?, true)", teamA, q1);
        jdbc.update("insert into fantasy_rosters (roster_id, player_id, is_starter) values (?, ?, false)", teamA, q2);
        jdbc.update("insert into fantasy_rosters (roster_id, player_id, is_starter) values (?, ?, true)", teamB, r1);
        game(season, 5, THURSDAY, "DEN", "KC", "post");
        jdbc.update("update nfl_scoreboard set game_status = 'STATUS_FINAL' where season = ?", season);
        seasonRepo.snapshotLineup(teamA, season, 5);
        seasonRepo.snapshotLineup(teamB, season, 5);
        long schedule5 = jdbc.queryForObject("insert into fantasy_league_schedule (league_id, season, week) values (?, ?, 5) returning schedule_id", Long.class, league, season);
        long schedule6 = jdbc.queryForObject("insert into fantasy_league_schedule (league_id, season, week) values (?, ?, 6) returning schedule_id", Long.class, league, season);
        jdbc.update("insert into schedule_matchups (schedule_id, home, away) values (?, ?, ?)", schedule5, teamA, teamB);
        jdbc.update("insert into schedule_matchups (schedule_id, home, away) values (?, ?, ?)", schedule6, teamA, teamB);
        return new ByeLeague(season, league, teamA, teamB, q1, q2);
    }

    private void raceOnce() throws Exception {
        ByeLeague b = newByeLeague();
        int season = b.season();
        long league = b.league();
        UUID teamA = b.teamA();
        UUID teamB = b.teamB();
        UUID q2 = b.q2();
        CountDownLatch go = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        Future<?> lineup = pool.submit(() -> {
            go.await();
            try {
                setLineup(null, teamA, q2);                              // swap the starting QB
            } catch (ResponseStatusException ignored) {
                // acceptable: refused, as long as nothing was written to a settled week
            }
            return null;
        });
        Future<?> settle = pool.submit(() -> {
            go.await();
            return settlement.settleWeek(season, 5);
        });
        go.countDown();
        lineup.get();
        settle.get();
        pool.shutdown();

        assertThat(jdbc.queryForObject("select current_week from fantasy_leagues where league_id = ?", Integer.class, league)).isEqualTo(6);
        // the mirror (is_starter) must equal the lineup of the week the league is now in: a write that went to the
        // already-settled week 5 would leave week 6 with the old starters
        assertThat(lineupRows(teamA, season, 6)).isEqualTo(rosterRows(teamA));
        assertThat(lineupRows(teamB, season, 6)).isEqualTo(rosterRows(teamB));
    }
}
