package com.example.StartOrBenchAPI.stats.season;

import com.example.StartOrBenchAPI.stats.season.dto.NflPlayerSeasonStatsDto;
import com.example.StartOrBenchAPI.stats.season.dto.NflPlayerSimplifiedStatsDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Handles HTTP requests for NFL player season stats. */
@RestController
@RequestMapping("/stats")
public class NflPlayerSeasonStatsController {
    private final NflPlayerSeasonStatsRepository repo;

    public NflPlayerSeasonStatsController(NflPlayerSeasonStatsRepository repo){
        this.repo = repo;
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
