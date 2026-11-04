package com.example.StartOrBenchAPI.nflplayers;


import com.example.StartOrBenchAPI.nflplayers.dto.NflPlayerDto;
import com.example.StartOrBenchAPI.nflplayers.dto.NflPlayerSummaryDto;
import com.example.StartOrBenchAPI.nflplayers.enums.NflPosition;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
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
    private final NflPlayerService service;

    public NflPlayerController(NflPlayerRepository repo, NflPlayerService service) {
        this.repo = repo;
        this.service = service;
    }

    /**
     * GET /players/getAllActive
     * Returns list of all active players
     */
    @GetMapping("/getAllActive")
    public ResponseEntity<List<NflPlayerDto>> getActivePlayers() {
        try {
            List<NflPlayerDto> players = repo.getActivePlayers();

            if (players.isEmpty()) {
                return ResponseEntity.noContent().build();
            }

            return ResponseEntity.ok(players);

        } catch (DataAccessException e) {
            return ResponseEntity.internalServerError().build(); // 500 error
        }
    }

    /**
     * GET /players/getAllActive/{position}?page={page}&size={size}
     * Returns a paginated list of active NFL players filtered by position.
     *
     * @param position NFL position (e.g. WR, QB, RB) — case-insensitive
     * @param page     Zero-indexed page number (default: 0)
     * @param size     Number of results per page (default: 25)
     * @return 200 with player list, 204 if no results, 400 if position is invalid, 500 on DB error
     */
    @GetMapping("/getAllActive/{position}")
    public ResponseEntity<List<NflPlayerDto>> getActiveByPosition(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @PathVariable String position) {

        try {
            NflPosition pos = NflPosition.valueOf(position.toUpperCase());

            List<NflPlayerDto> players = repo.getActiveByPosition(page, size, pos.name());

            if (players.isEmpty()) {
                return ResponseEntity.noContent().build();
            }
            return ResponseEntity.ok(players);

        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        } catch (DataAccessException e) {
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * GET /players/getAllActive/{position}/all
     * Returns list of all active players by position
     */
    @GetMapping("/getAllActive/{position}/all")
    public ResponseEntity<List<NflPlayerDto>> getActiveByPosition(@PathVariable String position) {
        try {
            NflPosition pos = NflPosition.valueOf(position.toUpperCase());

            List<NflPlayerDto> players = repo.getActiveByPosition(pos.name());

            if (players.isEmpty()) {
                return ResponseEntity.noContent().build();
            }
            return ResponseEntity.ok(players);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        } catch (DataAccessException e) {
            return ResponseEntity.internalServerError().build(); // 500 error
        }
    }

    /**
     * GET /players/{playerId}?week={week} — returns the player, or 404 if not found.
     * Returns 400 automatically if the UUID format is invalid.
     *
     * @param week pins the returned projection to this week (e.g. a league's current_week, so
     *             it agrees with a matchup total computed for that same week); omit for the
     *             latest week with projections loaded.
     */
    @GetMapping("/{playerId}")
    public ResponseEntity<NflPlayerSummaryDto> findById(
            @PathVariable UUID playerId,
            @RequestParam(required = false) Integer week) {
        return repo.findById(playerId, week)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * GET /players?name={query} — returns players whose full name matches the query (case-insensitive).
     * Always returns 200, with an empty list if no matches are found.
     */
    @GetMapping(params = "name")
    public List<NflPlayerSummaryDto> searchByName(@RequestParam String name) {
        return repo.searchByName(name); // ideally ILIKE %name%
    }

    /**
     * POST /players/batch — upserts players from the weekly player job, matched on gsis_id. Body is a bare JSON array
     * (snake_case keys). Returns the nfl_player_info rows written, or 400 if the list is empty, a row has no gsis_id,
     * or a team doesn't exist. SERVICE role only (SecurityConfig).
     */
    @PostMapping("/batch")
    public ResponseEntity<Integer> postPlayerBatch(@RequestBody @NotEmpty List<@Valid NflPlayerDto> rows) {
        try {
            return ResponseEntity.ok(service.upsertPlayers(rows));
        } catch (DataIntegrityViolationException e) {
            return ResponseEntity.badRequest().build();
        }
    }
}
