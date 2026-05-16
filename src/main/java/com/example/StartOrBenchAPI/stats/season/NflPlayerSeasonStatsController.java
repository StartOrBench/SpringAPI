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

@RestController
@RequestMapping("/stats/{season}")
public class NflPlayerSeasonStatsController {
    private final NflPlayerSeasonStatsRepository repo;

    public NflPlayerSeasonStatsController(NflPlayerSeasonStatsRepository repo){
        this.repo = repo;
    }

    @GetMapping("/simplified/{playerId}")
    public ResponseEntity<NflPlayerSeasonStatsDto> playerSimplifiedSeasonStats(@PathVariable UUID playerId, @PathVariable int season){
       return repo.getPlayerSimplifiedSeasonStats(playerId, season)
               .map(ResponseEntity::ok)
               .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/{playerId}")
    public ResponseEntity<NflPlayerSeasonStatsDto> playerSeasonStats(@PathVariable UUID playerId, @PathVariable int season){
        return repo.getPlayerSeasonStats(playerId, season)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/simplified/{nflTeamId}")
    public ResponseEntity<List<NflPlayerSimplifiedStatsDto>> nflTeamPlayersSimplifiedSeasonStats(@PathVariable int nflTeamId, @PathVariable int season){
        return repo.getNflTeamPlayersSimplifiedSeasonStats(nflTeamId, season)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/{nflTeamId}")
    public ResponseEntity<List<NflPlayerSeasonStatsDto>> nflTeamPlayersSeasonStats(@PathVariable int nflTeamId, @PathVariable int season){
        return repo.getNflTeamPlayersSeasonStats(nflTeamId, season)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}
