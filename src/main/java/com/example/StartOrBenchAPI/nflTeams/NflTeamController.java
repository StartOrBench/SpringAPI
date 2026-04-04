package com.example.StartOrBenchAPI.nflTeams;

import com.example.StartOrBenchAPI.nflTeams.dto.NflTeamDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Handles HTTP requests for NFL team data.
 */
@RestController
@RequestMapping("/teams")
public class NflTeamController {

    private final NflTeamRepository repo;

    public NflTeamController(NflTeamRepository repo) {
        this.repo = repo;
    }


    /**
     * GET /teams/{teamKey} — returns the team, or 404 if not found.
     * {@code teamKey} is uppercased before lookup (e.g. "kc" → "KC").
     */
    @GetMapping("/{teamKey}")
    public ResponseEntity<NflTeamDto> getByTeamKey(@PathVariable String teamKey) {

        return repo.findByTeamKey(teamKey.toUpperCase())
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}
