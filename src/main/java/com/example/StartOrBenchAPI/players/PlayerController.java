package com.example.StartOrBenchAPI.players;


import com.example.StartOrBenchAPI.players.dto.PlayerDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/players")
public class PlayerController {

    private final PlayerRepository repo;

    public PlayerController(PlayerRepository repo){
        this.repo = repo;
    }

    /**
     * GET /players/{id}
     *
     * Retrieves a single player by their unique UUID.
     *
     * This endpoint represents a direct resource lookup.
     * - Returns 200 OK with a PlayerDto if the player exists.
     * - Returns 404 Not Found if no player exists with the given ID.
     * - Returns 400 Bad Request automatically if the UUID format is invalid.
     *
     * This endpoint is for retrieving one specific resource,
     * not for searching or filtering.
     */
    @GetMapping("/{id}")
    public ResponseEntity<PlayerDto> getById(@PathVariable UUID id){
        return repo.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * GET /players?playerName=...
     *
     * Searches for players matching the provided name.
     *
     * This endpoint represents a collection query (filtering),
     * not a single resource lookup.
     *
     * - Always returns 200 OK.
     * - Returns a list of PlayerDto objects.
     * - Returns an empty list [] if no players match.
     *
     * Search endpoints return collections, even when no results exist,
     * because "no matches" is not considered an error.
     */
    @GetMapping
    public List<PlayerDto> search(@RequestParam String playerName) {
        return repo.findByName(playerName);
    }

}
