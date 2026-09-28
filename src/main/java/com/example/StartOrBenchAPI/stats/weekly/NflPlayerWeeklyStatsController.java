package com.example.StartOrBenchAPI.stats.weekly;

import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerPointsTrendDto;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerWeeklyStatsDto;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflWeeklyStatsSimplifiedDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Handles HTTP requests for NFL player weekly stats. */
@RestController
@RequestMapping("/stats/weekly")
public class NflPlayerWeeklyStatsController {
    private final NflPlayerWeeklyStatsRepository repo;

    public NflPlayerWeeklyStatsController(NflPlayerWeeklyStatsRepository repo){
        this.repo = repo;
    }

    /** GET  /stats/weekly/{week}/top_five — returns the top 5 fantasy performers for the given week. */
    @GetMapping("/{week}/top_five")
    public ResponseEntity<List<NflWeeklyStatsSimplifiedDto>> topFiveByWeek(@PathVariable int week){
        try{
            List<NflWeeklyStatsSimplifiedDto> topPlayers = repo.topFivePerformers(week);

            if(topPlayers.isEmpty()){
                return ResponseEntity.noContent().build();
            }
            else{
                return ResponseEntity.ok(topPlayers);
            }
        }catch(IllegalArgumentException e){
            return ResponseEntity.badRequest().build();
        }

    }

    /**
     * GET /stats/weekly/trend/{playerId} — every regular-season week of fantasy scoring
     * for a player, oldest week first, or 204 if the player has no weekly rows.
     *
     * The season is the latest one the player has at least two scored weeks in, so a
     * season that has only just kicked off falls back to the last one with form in it
     * rather than returning a single point. Every row carries its `season`, so the
     * caller can say which season it is showing.
     *
     * The literal `trend` segment takes precedence over the `{week}` variable in
     * the route below it, so this doesn't collide with the per-week lookups.
     */
    @GetMapping("/trend/{playerId}")
    public ResponseEntity<List<NflPlayerPointsTrendDto>> playerPointsTrend(@PathVariable UUID playerId){
        List<NflPlayerPointsTrendDto> trend = repo.getPlayerPointsTrend(playerId);

        if(trend.isEmpty()){
            return ResponseEntity.noContent().build();
        }
        else{
            return ResponseEntity.ok(trend);
        }
    }

    /** GET /stats/weekly/simple/{week}/{playerId} — returns simplified weekly stats for a player, or 404 if not found. */
    @GetMapping("/simple/{week}/{playerId}")
    public ResponseEntity<NflWeeklyStatsSimplifiedDto> simplifiedWeeklyPlayerStats(@PathVariable int week, @PathVariable UUID playerId){

        return repo.getPlayerWeeklyStats(week, playerId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());

    }

    /** GET /stats/weekly/{week}/{playerId} — returns full weekly stats for a player, or 404 if not found. */
    @GetMapping("/{week}/{playerId}")
    public ResponseEntity<NflPlayerWeeklyStatsDto> weeklyPlayerStats(@PathVariable int week, @PathVariable UUID playerId){

        return repo.getPlayerFullWeeklyStats(week, playerId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());

    }

    /**
     * GET /stats/weekly/{season}/{week}/all — returns full weekly stats for every player in the
     * given season/week in one call (e.g. for bulk model-training data pulls), or 204 if none found.
     */
    @GetMapping("/{season}/{week}/all")
    public ResponseEntity<List<NflPlayerWeeklyStatsDto>> allWeeklyPlayerStats(@PathVariable int season, @PathVariable int week) {
        List<NflPlayerWeeklyStatsDto> stats = repo.getAllPlayerWeeklyStats(season, week);

        if (stats.isEmpty()) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok(stats);
    }
}
