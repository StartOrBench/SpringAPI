package com.example.StartOrBenchAPI.fantasy.leagues;

import com.example.StartOrBenchAPI.fantasy.ruleset.ScoringEngine;
import org.springframework.stereotype.Service;

@Service
public class FantasyLeagueService {
    private final FantasyLeagueRepository leagueRepo;
    private final ScoringEngine scoringEngine;

    public FantasyLeagueService(FantasyLeagueRepository repo, ScoringEngine scoringEngine) {
        this.leagueRepo = repo;
        this.scoringEngine = scoringEngine;
    }



    // TODO
    // New options / endpoints and services to create.

    // Create New League

    // Invite new player to League

    // propose trade

    // Accept / request / deny trades

    // roster changes

    // setting / changing league settings

    // Updating league scores

    //


}
