package com.example.StartOrBenchAPI.fantasy.leagues;

import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.CreateLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.NewLeagueDto;
import com.example.StartOrBenchAPI.fantasy.ruleset.RulesetPresets;
import com.example.StartOrBenchAPI.fantasy.ruleset.RulesetV1;
import com.example.StartOrBenchAPI.fantasy.ruleset.ScoringEngine;
import org.springframework.stereotype.Service;

import java.math.BigInteger;
import java.util.Optional;

@Service
public class LeagueService {
    private final FantasyLeagueRepository repo;
    private final ScoringEngine scoringEngine;

    public LeagueService(FantasyLeagueRepository repo, ScoringEngine scoringEngine) {
        this.repo = repo;
        this.scoringEngine = scoringEngine;
    }

    // Create New League
    public Optional<FantasyLeagueDto> createNewLeague(CreateLeagueDto request){

        if ( request.leagueName() == null || request.leagueName().isBlank() ){
            throw new IllegalArgumentException("League name required");
        }
        BigInteger commissionerId = BigInteger.valueOf(1);
        RulesetV1 rules = RulesetPresets.build(request.rosterPreset(), request.scoringPreset());

        NewLeagueDto newLeague = new NewLeagueDto(
            commissionerId,
            request.leagueName(),
            request.joinPolicy().toString(),
            request.visibility().toString(),
            rules.roster().maxRosterSize(),
            rules
        );

        return repo.createNewLeague(newLeague);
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
