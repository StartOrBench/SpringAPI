package com.example.StartOrBenchAPI.fantasy.leagues;

import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.CreateLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.LeagueUpdateDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.NewLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.UpdateLeagueDto;
import com.example.StartOrBenchAPI.fantasy.ruleset.RulesetPresets;
import com.example.StartOrBenchAPI.fantasy.ruleset.RulesetV1;
import com.example.StartOrBenchAPI.fantasy.ruleset.ScoringEngine;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.TeamInfoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

@Service
public class LeagueService {
    private final FantasyLeagueRepository repo;
    private final TeamInfoRepository teamInfoRepo;
    private final ScoringEngine scoringEngine;

    public LeagueService(
            FantasyLeagueRepository repo,
            TeamInfoRepository teamInfoRepo,
            ScoringEngine scoringEngine) {
        this.repo = repo;
        this.teamInfoRepo = teamInfoRepo;
        this.scoringEngine = scoringEngine;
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
        if (teamInfoRepo.createCommissionerTeam(
                league.leagueId(),
                commissionerId,
                request.commissionerTeamNames()).isEmpty()) {
            throw new IllegalStateException("Unable to create commissioner team");
        }

        return createdLeague;
    }

    /**
     * Applies a commissioner's edits to a league. Caller authorization happens in the controller;
     * this enforces what's allowed to change: only native (SOB) leagues, no shrinking below the
     * current team count, and no ruleset changes once the season is underway.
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
            if (league.currentWeek() != null && league.currentWeek() > 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Roster and scoring rules can't change once the season has started");
            }
            rules = RulesetPresets.build(request.rosterPreset(), request.scoringPreset());
            maxRosterSize = rules.roster().maxRosterSize();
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
