package com.example.StartOrBenchAPI.fantasy.leagues;

import com.example.StartOrBenchAPI.fantasy.draft.DraftRepository;
import com.example.StartOrBenchAPI.fantasy.events.LeagueEventRepository;
import com.example.StartOrBenchAPI.fantasy.events.LeagueEventType;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.CreateLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.LeagueUpdateDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.NewLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.UpdateLeagueDto;
import com.example.StartOrBenchAPI.fantasy.ruleset.RulesetPresets;
import com.example.StartOrBenchAPI.fantasy.ruleset.RulesetV1;
import com.example.StartOrBenchAPI.fantasy.ruleset.ScoringEngine;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.TeamInfoRepository;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.TeamInfoDto;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class LeagueService {
    private final FantasyLeagueRepository repo;
    private final TeamInfoRepository teamInfoRepo;
    private final ScoringEngine scoringEngine;
    private final LeagueEventRepository eventRepo;
    private final DraftRepository draftRepo;

    public LeagueService(
            FantasyLeagueRepository repo,
            TeamInfoRepository teamInfoRepo,
            ScoringEngine scoringEngine,
            LeagueEventRepository eventRepo,
            DraftRepository draftRepo) {
        this.repo = repo;
        this.teamInfoRepo = teamInfoRepo;
        this.scoringEngine = scoringEngine;
        this.eventRepo = eventRepo;
        this.draftRepo = draftRepo;
    }

    // Create New League
    @Transactional
    public Optional<FantasyLeagueDto> createNewLeague( UUID commissionerId, CreateLeagueDto request){

        if ( request.leagueName() == null || request.leagueName().isBlank() ){
            throw new IllegalArgumentException("League name required");
        }

        RulesetV1 rules = RulesetPresets.build(request.rosterPreset(), request.scoringPreset());

        NewLeagueDto newLeague = new NewLeagueDto(
            commissionerId,
            request.season(),
            request.leagueName(),
            request.visibility(),
            request.joinPolicy(),
            rules.roster().maxRosterSize(),
            request.numTeams(),
            rules
        );

        Optional<FantasyLeagueDto> createdLeague = repo.createNewLeague(newLeague);
        if (createdLeague.isEmpty()) {
            return Optional.empty();
        }

        FantasyLeagueDto league = createdLeague.get();
        TeamInfoDto commissionerTeam = teamInfoRepo.createTeam(
                league.leagueId(),
                commissionerId,
                request.commissionerTeamNames())
                .orElseThrow(() -> new IllegalStateException("Unable to create commissioner team"));

        eventRepo.record(league.leagueId(), LeagueEventType.LEAGUE_CREATED, commissionerId, commissionerId, false,
                Map.of("leagueName", league.leagueName(), "commissionerUsername", commissionerTeam.ownerName()));

        return createdLeague;
    }

    /**
     * Applies a commissioner's edits to a league. Caller authorization happens in the controller;
     * this enforces what's allowed to change: only native (SOB) leagues, no shrinking below the
     * current team count, and no ruleset changes once the season is underway, and no team-count or roster/scoring changes once the draft has started.
     * Throws ResponseStatusException: 400 bad request, 404 no such league, 409 not allowed in this state.
     */
    @Transactional
    public FantasyLeagueDto updateLeague(Long leagueId, UpdateLeagueDto request) {
        FantasyLeagueDto league = repo.findById(leagueId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "League not found"));

        if (!"SOB".equals(league.provider())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Imported leagues are managed by their provider and can't be edited here");
        }

        boolean hasRoster = request.rosterPreset() != null;
        boolean hasScoring = request.scoringPreset() != null;
        if (hasRoster != hasScoring) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "rosterPreset and scoringPreset must be sent together");
        }

        RulesetV1 rules = null;
        Integer maxRosterSize = null;
        if (hasRoster) {
            if (draftRepo.isDraftStarted(leagueId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Roster and scoring rules can't change once the draft has started");
            }
            if (league.currentWeek() != null && league.currentWeek() > 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Roster and scoring rules can't change once the season has started");
            }
            rules = RulesetPresets.build(request.rosterPreset(), request.scoringPreset());
            maxRosterSize = rules.roster().maxRosterSize();
        }

        if (request.numTeams() != null && request.numTeams() != league.numTeams()
                && draftRepo.isDraftStarted(leagueId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "numTeams can't change once the draft has started");
        }
        if (request.numTeams() != null && request.numTeams() < repo.countTeams(leagueId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "numTeams can't be lower than the number of teams already in the league");
        }

        LeagueUpdateDto update = new LeagueUpdateDto(
                request.leagueName() == null ? null : request.leagueName().strip(),
                request.visibility(), request.joinPolicy(), request.numTeams(), maxRosterSize, rules);

        return repo.updateLeague(leagueId, update)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "League not found"));
    }

    /**
     * Deletes a league and everything scoped to it (teams, rosters, schedule, matchups).
     * Caller authorization happens in the controller. 404 if the league doesn't exist.
     */
    @Transactional
    public void deleteLeague(Long leagueId) {
        if (!repo.deleteLeague(leagueId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "League not found");
        }
    }

    // TODO

    // Invite new player to League

    // propose trade

    // Accept / request / deny trades

    // roster changes

    // setting / changing league settings

    // Updating league scores

    //

    // controller (CRUD operation)  -> service layer (business logic multiple repo calls etc. )  -> repo( sql logic )

}
