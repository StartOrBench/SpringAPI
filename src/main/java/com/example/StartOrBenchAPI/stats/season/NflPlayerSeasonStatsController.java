package com.example.StartOrBenchAPI.stats.season;

import com.example.StartOrBenchAPI.stats.season.dto.NflPlayerSeasonStatsDto;
import com.example.StartOrBenchAPI.stats.season.dto.NflPlayerSimplifiedStatsDto;
import com.example.StartOrBenchAPI.stats.season.dto.SeasonFantasySummaryDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Handles HTTP requests for NFL player season stats. */
@RestController
@RequestMapping("/stats")
public class NflPlayerSeasonStatsController {
    private final NflPlayerSeasonStatsRepository repo;
    private final NflPlayerSeasonStatsService service;

    public NflPlayerSeasonStatsController(NflPlayerSeasonStatsRepository repo, NflPlayerSeasonStatsService service){
        this.repo = repo;
        this.service = service;
    }

    /** POST /stats/season/final/batch — upserts final season player rows from the nightly stats job. Body is a bare
     * JSON array (snake_case keys). Returns the number of rows written, or 400 if the list is empty, a row is
     * missing a key, or a player doesn't exist. SERVICE role only (SecurityConfig).
     */
    @PostMapping("/season/final/batch")
    public ResponseEntity<Integer> postFinalStatsBatch(@RequestBody @NotEmpty List<@Valid NflPlayerSeasonStatsDto> rows) {
        try {
            return ResponseEntity.ok(service.upsertStats(rows));
        } catch (DataIntegrityViolationException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * GET /stats/season/fantasySummaries — every fantasy-position player's and defense's current regular-season
     * line (avg, total, projected, last week; PPR, kickers computed), the same numbers player search returns.
     */
    @GetMapping("/season/fantasySummaries")
    public List<SeasonFantasySummaryDto> seasonFantasySummaries() {
        return repo.seasonFantasySummaries();
    }

    /** GET /stats/{season}/simplified/{playerId} — returns simplified season stats for a player, or 404 if not found. */
    @GetMapping("/{season}/playerStats/simplified/{playerId}")
    public ResponseEntity<NflPlayerSimplifiedStatsDto> playerSimplifiedSeasonStats(@PathVariable UUID playerId, @PathVariable int season){
       return repo.getPlayerSimplifiedSeasonStats(playerId, season)
               .map(ResponseEntity::ok)
               .orElse(ResponseEntity.notFound().build());
    }

    /** GET /stats/{season}/{playerId} — returns full season stats for a player, or 404 if not found. */
    @GetMapping("/{season}/playerStats/{playerId}")
    public ResponseEntity<NflPlayerSeasonStatsDto> playerSeasonStats(@PathVariable UUID playerId, @PathVariable int season){
        return repo.getPlayerSeasonStats(playerId, season)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /** GET /stats/{season}/simplified/{nflTeamId} — returns simplified season stats for all players on the given team, or 404 if not found. */
    @GetMapping("/{season}/teamStats/simplified/{nflTeamId}")
    public ResponseEntity<List<NflPlayerSimplifiedStatsDto>> nflTeamPlayersSimplifiedSeasonStats(@PathVariable UUID nflTeamId, @PathVariable int season){
        return repo.getNflTeamPlayersSimplifiedSeasonStats(nflTeamId, season)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /** GET /stats/{season}/{nflTeamId} — returns full season stats for all players on the given team, or 404 if not found. */
    @GetMapping("/{season}/teamStats/{nflTeamId}")
    public ResponseEntity<List<NflPlayerSeasonStatsDto>> nflTeamPlayersSeasonStats(@PathVariable UUID nflTeamId, @PathVariable int season){
        return repo.getNflTeamPlayersSeasonStats(nflTeamId, season)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}
