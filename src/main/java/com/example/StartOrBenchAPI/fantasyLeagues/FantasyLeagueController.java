package com.example.StartOrBenchAPI.fantasyLeagues;

import com.example.StartOrBenchAPI.fantasyLeagues.dto.FantasyLeagueDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/fantasyLeagues")
public class FantasyLeagueController {

    private final FantasyLeagueRepository repo;

    public FantasyLeagueController(FantasyLeagueRepository repo) {
        this.repo = repo;
    }

    @GetMapping("/{leagueId}")
    public ResponseEntity<FantasyLeagueDto> getById(@PathVariable Integer leagueId) {
        return repo.findById(leagueId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}
