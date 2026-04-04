package com.example.StartOrBenchAPI.nflPlayers;


import com.example.StartOrBenchAPI.nflPlayers.dto.NflPlayerDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Handles HTTP requests for NFL player data.
 */
@RestController
@RequestMapping("/players")
public class NflPlayerController {

    private final NflPlayerRepository repo;

    public NflPlayerController(NflPlayerRepository repo) {
        this.repo = repo;
    }

    /**
     * GET /players/{playerId} — returns the player, or 404 if not found.
     * Returns 400 automatically if the UUID format is invalid.
     */
    @GetMapping("/{playerId}")
    public ResponseEntity<NflPlayerDto> getById(@PathVariable UUID playerId) {
        return repo.findById(playerId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * GET /players?name={query} — returns players whose full name matches the query (case-insensitive).
     * Always returns 200, with an empty list if no matches are found.
     */
    @GetMapping(params = "name")
    public List<NflPlayerDto> search(@RequestParam String name) {
        return repo.searchByName(name); // ideally ILIKE %name%
    }
}
