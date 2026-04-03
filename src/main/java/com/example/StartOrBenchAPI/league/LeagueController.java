package com.example.StartOrBenchAPI.league;

import com.example.StartOrBenchAPI.league.dto.LeagueDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/leagues")
public class LeagueController {

    private final LeagueRepository repo;

    public LeagueController(LeagueRepository repo) {
        this.repo = repo;
    }

    @GetMapping("/{leagueId}")
    public ResponseEntity<LeagueDto> getById(@PathVariable Integer leagueId) {
        return repo.findById(leagueId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}
