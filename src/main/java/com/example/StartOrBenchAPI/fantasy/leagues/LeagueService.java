package com.example.StartOrBenchAPI.fantasy.leagues;

import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.CreateLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.NewLeagueDto;
import com.example.StartOrBenchAPI.fantasy.ruleset.RulesetPresets;
import com.example.StartOrBenchAPI.fantasy.ruleset.RulesetV1;
import com.example.StartOrBenchAPI.fantasy.ruleset.ScoringEngine;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.TeamInfoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
