package com.example.StartOrBenchAPI.fantasy.leagues;

import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.CreateLeagueDto;
import com.example.StartOrBenchAPI.fantasy.ruleset.ScoringEngine;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class LeagueService {
    private final FantasyLeagueRepository repo;
    private final ScoringEngine scoringEngine;

    public LeagueService(FantasyLeagueRepository repo, ScoringEngine scoringEngine) {
        this.repo = repo;
        this.scoringEngine = scoringEngine;
    }

    // TODO

    // Create New League
    public Optional<FantasyLeagueDto> createNewLeague(CreateLeagueDto request){
        if ( request.leagueName() == null || request.leagueName().isBlank() ){
            throw new IllegalArgumentException("League name required");
        }
        return repo.createNewLeague(request);
    }

    // Invite new player to League

    // propose trade

    // Accept / request / deny trades

    // roster changes

    // setting / changing league settings

    // Updating league scores

    //

    // controller (CRUD operation)  -> service layer (business logic multiple repo calls etc. )  -> repo( sql logic )

}
