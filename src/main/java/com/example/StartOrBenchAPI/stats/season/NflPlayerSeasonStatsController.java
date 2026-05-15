package com.example.StartOrBenchAPI.stats.season;

import com.example.StartOrBenchAPI.stats.season.dto.NflPlayerSeasonStatsDto;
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
    public ResponseEntity<NflPlayerSeasonStatsDto> getPlayerSimplifiedSeasonStats(@PathVariable UUID playerId, @PathVariable int season){
       return null;
    }

    @GetMapping("/{playerId}")
    public ResponseEntity<NflPlayerSeasonStatsDto> getPlayerSeasonStats(@PathVariable UUID playerId, @PathVariable int season){
        return null;
    }

    @GetMapping("/simplified/{nflTeamId}")
    public ResponseEntity<List<NflPlayerSeasonStatsDto>> getNflTeamPlayersSimplifiedSeasonStats(@PathVariable int nflTeamId, @PathVariable int season){
        return null;
    }

    @GetMapping("/{nflTeamId}")
    public ResponseEntity<List<NflPlayerSeasonStatsDto>> getNflTeamPlayersSeasonStats(@PathVariable int nflTeamId, @PathVariable int season){
        return null;
    }
}
