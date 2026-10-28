package com.example.StartOrBenchAPI.fantasy.settlement;

import com.example.StartOrBenchAPI.fantasy.events.LeagueEventRepository;
import com.example.StartOrBenchAPI.fantasy.events.LeagueEventType;
import com.example.StartOrBenchAPI.fantasy.ruleset.RulesetV1;
import com.example.StartOrBenchAPI.fantasy.ruleset.ScoringConfig;
import com.example.StartOrBenchAPI.fantasy.ruleset.ScoringEngine;
import com.example.StartOrBenchAPI.fantasy.season.SeasonLeague;
import com.example.StartOrBenchAPI.fantasy.season.SeasonRepository;
import com.example.StartOrBenchAPI.fantasy.settlement.SettlementRepository.GameCounts;
import com.example.StartOrBenchAPI.fantasy.settlement.SettlementRepository.WeekMatchup;
import com.example.StartOrBenchAPI.fantasy.settlement.dto.SettleResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Scores a finished NFL week for every native league that is waiting on it, ranks the teams, and moves each league
 * on to the next week. Each league is its own transaction under its row lock, so one league's failure never touches
 * another, a second concurrent call finds nothing left to do, and running it again changes nothing.
 * <p>
 * A league is settled only when every NFL game of the week is final and every starter's stats are final; otherwise
 * it is reported as skipped and left completely untouched (the weekly job retries). Deliberately not
 * {@code @Transactional}: the per-league transactions are opened here.
 */
@Service
public class WeeklySettlementService {
    private static final Logger log = LoggerFactory.getLogger(WeeklySettlementService.class);

    static final String GAMES_NOT_FINAL = "GAMES_NOT_FINAL";
    static final String STATS_NOT_FINAL = "STATS_NOT_FINAL";
    static final String ERROR = "ERROR";

    private final SettlementRepository settlementRepo;
    private final SeasonRepository seasonRepo;
    private final LeagueEventRepository eventRepo;
    private final ScoringEngine scoringEngine;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate tx;

    public WeeklySettlementService(SettlementRepository settlementRepo, SeasonRepository seasonRepo,
                                   LeagueEventRepository eventRepo, ScoringEngine scoringEngine,
                                   ObjectMapper objectMapper, PlatformTransactionManager txManager) {
        this.settlementRepo = settlementRepo;
        this.seasonRepo = seasonRepo;
        this.eventRepo = eventRepo;
        this.scoringEngine = scoringEngine;
        this.objectMapper = objectMapper;
        this.tx = new TransactionTemplate(txManager);
    }

    /** What happened to one league: settled, skipped with a reason, or nothing to do (already moved on). */
    private record Outcome(SettleResponse.Settled settled, String skipReason) {
        static Outcome nothingToDo() {
            return new Outcome(null, null);
        }

        static Outcome skipped(String reason) {
            return new Outcome(null, reason);
        }

        static Outcome settled(SettleResponse.Settled s) {
            return new Outcome(s, null);
        }
    }

    public SettleResponse settleWeek(int season, int week) {
        List<SettleResponse.Settled> settled = new ArrayList<>();
        List<SettleResponse.Skipped> skipped = new ArrayList<>();

        for (long leagueId : settlementRepo.eligibleLeagues(season, week)) {
            try {
                Outcome outcome = tx.execute(status -> settleLeague(leagueId, season, week));
                if (outcome == null) {
                    continue;
                }
                if (outcome.settled() != null) {
                    settled.add(outcome.settled());
                } else if (outcome.skipReason() != null) {
                    skipped.add(new SettleResponse.Skipped(leagueId, outcome.skipReason()));
                }
            } catch (RuntimeException e) {
                log.error("Settling league {} season {} week {} failed", leagueId, season, week, e);
                skipped.add(new SettleResponse.Skipped(leagueId, ERROR));
            }
        }
        return new SettleResponse(settled, skipped);
    }

    private Outcome settleLeague(long leagueId, int season, int week) {
        // another call may have settled this league since the list was read
        SeasonLeague league = seasonRepo.lockLeague(leagueId).orElse(null);
        if (league == null || !"IN_SEASON".equals(league.status()) || league.season() != season
                || league.currentWeek() == null || league.currentWeek() != week) {
            return Outcome.nothingToDo();
        }

        GameCounts games = settlementRepo.gameCounts(season, week);
        if (games.total() == 0 || games.unfinished() > 0) {
            return Outcome.skipped(GAMES_NOT_FINAL);
        }

        if (settlementRepo.lineupRowCount(leagueId, season, week) == 0) {
            throw new IllegalStateException("League " + leagueId + " has no lineups for week " + week);
        }
        List<StarterRow> starters = settlementRepo.starters(leagueId, season, week);
        if (!starters.stream().allMatch(StarterRow::statsFinal)) {
            return Outcome.skipped(STATS_NOT_FINAL);
        }

        ScoringConfig scoring = scoringConfig(league);
        Map<UUID, BigDecimal> teamPoints = new HashMap<>();
        for (StarterRow s : starters) {
            teamPoints.merge(s.teamId(), pointsFor(s, scoring), BigDecimal::add);
        }

        List<WeekMatchup> matchups = settlementRepo.lockWeekMatchups(leagueId, season, week);
        if (matchups.isEmpty()) {
            throw new IllegalStateException("League " + leagueId + " has no matchups for week " + week);
        }
        for (WeekMatchup m : matchups) {
            BigDecimal home = pointsOf(teamPoints, m.home());
            BigDecimal away = pointsOf(teamPoints, m.away());
            int cmp = home.compareTo(away);
            settlementRepo.settleMatchup(m.matchupId(), home, away, cmp > 0 ? "H" : cmp < 0 ? "A" : "T");
        }
        settlementRepo.recomputeStandings(leagueId);

        int lastWeek = seasonRepo.scheduleBounds(leagueId, season)
                .orElseThrow(() -> new IllegalStateException("League " + leagueId + " has no schedule"))[1];
        String status;
        int newCurrentWeek;
        if (week >= lastWeek) {
            status = "REGULAR_SEASON_COMPLETE";
            newCurrentWeek = week; // frozen at the last scheduled week
        } else {
            status = "IN_SEASON";
            newCurrentWeek = week + 1;
            settlementRepo.copyLineupForward(leagueId, season, week);
        }
        settlementRepo.advance(leagueId, newCurrentWeek, status);
        eventRepo.record(leagueId, LeagueEventType.WEEK_SETTLED, null, null, false,
                Map.of("season", season, "week", week, "leagueStatus", status));
        return Outcome.settled(new SettleResponse.Settled(leagueId, week, newCurrentWeek, status));
    }

    private BigDecimal pointsFor(StarterRow s, ScoringConfig scoring) {
        if (!s.hasGame()) {
            return BigDecimal.ZERO;
        }
        if (s.defId() != null) {
            return scoringEngine.defensePoints(s.defPoints());
        }
        if (!s.hasPlayerRow()) {
            return BigDecimal.ZERO; // did not play
        }
        return scoringEngine.playerPoints(new ScoringEngine.StatLine(s.position(), s.fantasyPointsPpr(), s.receptions(),
                s.fgUnder40(), s.fg40To49(), s.fg50Plus(), s.fgMissed(), s.patMade()), scoring);
    }

    private static BigDecimal pointsOf(Map<UUID, BigDecimal> teamPoints, UUID team) {
        return team == null ? BigDecimal.ZERO.setScale(2) : teamPoints.getOrDefault(team, BigDecimal.ZERO.setScale(2));
    }

    private ScoringConfig scoringConfig(SeasonLeague league) {
        try {
            if (league.leagueRules() == null || league.leagueRules().get("scoring") == null) {
                throw new IllegalStateException("League " + league.leagueId() + " has no scoring rules");
            }
            return objectMapper.treeToValue(league.leagueRules().get("scoring"), ScoringConfig.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Unreadable scoring rules for league " + league.leagueId(), e);
        }
    }
}
