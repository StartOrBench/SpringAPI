package com.example.StartOrBenchAPI.fantasy.season;

import com.example.StartOrBenchAPI.fantasy.events.LeagueEventRepository;
import com.example.StartOrBenchAPI.fantasy.events.LeagueEventType;
import com.example.StartOrBenchAPI.fantasy.rosters.FantasyRosterRepository;
import com.example.StartOrBenchAPI.fantasy.rosters.dto.RosterPlayerDto;
import com.example.StartOrBenchAPI.fantasy.ruleset.RosterConfig;
import com.example.StartOrBenchAPI.fantasy.season.dto.SeasonDto;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Starts a native league's regular season once its draft is complete: builds the round-robin schedule, gives every
 * team its first lineup and moves the league to IN_SEASON, all in one transaction under the league row lock.
 * Safe to call again: a league that is already IN_SEASON (or finished) is left alone.
 * Throws ResponseStatusException: 404 no such league, 409 not allowed in this state.
 */
@Service
public class ScheduleService {
    /** Regular-season length used when the league doesn't set num_weeks. */
    static final int DEFAULT_WEEKS = 14;
    /** The NFL regular season has 18 weeks. */
    static final int LAST_NFL_WEEK = 18;

    private final SeasonRepository seasonRepo;
    private final FantasyRosterRepository rosterRepo;
    private final LeagueEventRepository eventRepo;
    private final ObjectMapper objectMapper;

    public ScheduleService(SeasonRepository seasonRepo, FantasyRosterRepository rosterRepo,
                           LeagueEventRepository eventRepo, ObjectMapper objectMapper) {
        this.seasonRepo = seasonRepo;
        this.rosterRepo = rosterRepo;
        this.eventRepo = eventRepo;
        this.objectMapper = objectMapper;
    }

    /**
     * Generates the schedule for a DRAFT_COMPLETE league. Runs in its own transaction because it is also called
     * after the final pick has committed. 409 if the draft isn't complete yet, the league is imported, the team
     * count is odd, or no NFL week is left to schedule.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public SeasonDto generate(Long leagueId, UUID actorId) {
        SeasonLeague league = seasonRepo.lockLeague(leagueId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "League not found"));
        if (!"SOB".equals(league.provider())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Imported leagues have no schedule here");
        }
        String status = league.status();
        if ("IN_SEASON".equals(status) || "REGULAR_SEASON_COMPLETE".equals(status)) {
            return describe(league);
        }
        if (!"DRAFT_COMPLETE".equals(status)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The draft must be complete before the season starts");
        }

        List<UUID> teams = seasonRepo.teamIds(leagueId);
        if (teams.size() < 2 || teams.size() % 2 != 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A season needs an even number of teams, at least 2 (has " + teams.size() + ")");
        }

        int startWeek = firstWeek(league);
        int numWeeks = league.numWeeks() == null ? DEFAULT_WEEKS : league.numWeeks();
        int weeks = Math.min(numWeeks, LAST_NFL_WEEK - startWeek + 1);

        List<List<ScheduleBuilder.Pairing>> season = ScheduleBuilder.roundRobin(teams, weeks);
        for (int i = 0; i < season.size(); i++) {
            seasonRepo.insertWeek(leagueId, league.season(), startWeek + i, season.get(i));
        }

        RosterConfig slots = rosterConfig(league);
        for (UUID team : teams) {
            seedFirstLineup(team, slots);
            seasonRepo.snapshotLineup(team, league.season(), startWeek);
        }

        seasonRepo.activate(leagueId, weeks, startWeek);
        eventRepo.record(leagueId, LeagueEventType.SCHEDULE_GENERATED, actorId, null, false,
                Map.of("startWeek", startWeek, "weeks", weeks, "teams", teams.size()));
        return new SeasonDto(leagueId, "IN_SEASON", startWeek, weeks, startWeek);
    }

    /**
     * Records that generation failed after the final pick committed, so the commissioner can see why and retry.
     * Own transaction, because the one that triggered generation has already finished.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(Long leagueId, String reason) {
        eventRepo.record(leagueId, LeagueEventType.SCHEDULE_GENERATION_FAILED, null, null, true,
                Map.of("reason", reason == null ? "unknown" : reason));
    }

    private SeasonDto describe(SeasonLeague league) {
        return new SeasonDto(league.leagueId(), league.status(), league.startWeek(), league.numWeeks(), league.currentWeek());
    }

    /** The first unplayed NFL week; week 1 when the season's games haven't been loaded yet. */
    private int firstWeek(SeasonLeague league) {
        if (seasonRepo.scoreboardRowCount(league.season()) == 0) {
            return 1;
        }
        return seasonRepo.firstUnstartedWeek(league.season())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                        "Every NFL week of " + league.season() + " has already started"));
    }

    /** If nobody has set a lineup, starts the best-fitting earliest picks; a lineup the owner already set is kept. */
    private void seedFirstLineup(UUID team, RosterConfig slots) {
        List<RosterPlayerDto> roster = rosterRepo.findDetailedByTeamId(team);
        if (roster.stream().anyMatch(RosterPlayerDto::isStarter)) {
            return;
        }
        List<LineupDefaults.Candidate> inDraftOrder = roster.stream()
                .sorted(Comparator.comparingInt(RosterPlayerDto::id))
                .map(r -> new LineupDefaults.Candidate(r.id(), r.position()))
                .toList();
        Set<Integer> starters = LineupDefaults.chooseStarters(slots, inDraftOrder);
        rosterRepo.setStarters(team, List.copyOf(starters));
    }

    private RosterConfig rosterConfig(SeasonLeague league) {
        JsonNode rules = league.leagueRules();
        try {
            if (rules == null || rules.get("roster") == null) {
                throw new IllegalStateException("League " + league.leagueId() + " has no roster rules");
            }
            return objectMapper.treeToValue(rules.get("roster"), RosterConfig.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Unreadable roster rules for league " + league.leagueId(), e);
        }
    }
}
