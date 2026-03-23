package com.example.StartOrBenchAPI.nflPlayers;


import com.example.StartOrBenchAPI.nflPlayers.dto.NflPlayerDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/players")
public class NflPlayerController {

    private final NflPlayerRepository repo;

    public NflPlayerController(NflPlayerRepository repo) {
        this.repo = repo;
    }

    /**
     * GET /players/{id}
     * Retrieves a single player by their unique ID.
     *
     * This endpoint represents a direct resource lookup.
     * - Returns 200 OK with a PlayerDto if the player exists.
     * - Returns 404 Not Found if no player exists with the given ID.
     * - Returns 400 Bad Request automatically if the UUID format is invalid.
     */
    @GetMapping("/{playerId}")
    public ResponseEntity<NflPlayerDto> getById(@PathVariable UUID playerId) {
        return repo.findById(playerId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * GET /players?playerName=...
     * Searches for players matching the provided name.
     *
     * This endpoint represents a collection query (filtering),
     * not a single resource lookup.
     *
     * - Always returns 200 OK.
     * - Returns a list of PlayerDto objects.
     * - Returns an empty list [] if no players match.
     */
    @GetMapping(params = "name")
    public List<NflPlayerDto> search(@RequestParam String name) {
        return repo.searchByName(name); // ideally ILIKE %name%
    }
}
