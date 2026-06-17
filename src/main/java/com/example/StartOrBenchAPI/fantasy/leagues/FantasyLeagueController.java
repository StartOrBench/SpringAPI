package com.example.StartOrBenchAPI.fantasy.leagues;

import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Handles HTTP requests for fantasy league data. */
@RestController
@RequestMapping("/fantasy/leagues")
public class FantasyLeagueController {

    private final FantasyLeagueRepository repo;

    public FantasyLeagueController(FantasyLeagueRepository repo) {
        this.repo = repo;
    }

    /** GET /fantasy/leagues/{leagueId} — returns the league, or 404 if not found. */
    @GetMapping("/{leagueId}")
    public ResponseEntity<FantasyLeagueDto> getById(@PathVariable Integer leagueId) {
        return repo.findById(leagueId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // New options / endpoints and services to create.

    // Create New League

    // Invite new player to League

    // propose trade

    // Accept / request / deny trades
}
