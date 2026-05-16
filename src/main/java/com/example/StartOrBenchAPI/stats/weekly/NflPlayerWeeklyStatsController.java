package com.example.StartOrBenchAPI.stats.weekly;

import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerWeeklyStatsDto;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflWeeklyStatsSimplifiedDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/stats/weekly")
public class NflPlayerWeeklyStatsController {
    private final NflPlayerWeeklyStatsRepository repo;

    public NflPlayerWeeklyStatsController(NflPlayerWeeklyStatsRepository repo){
        this.repo = repo;
    }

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

    @GetMapping("/simple/{week}/{playerId}")
    public ResponseEntity<NflWeeklyStatsSimplifiedDto> simplifiedWeeklyPlayerStats(@PathVariable int week, @PathVariable int playerId){

        return repo.getPlayerWeeklyStats(week, playerId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());

    }

    @GetMapping("/{week}/{playerId}")
    public ResponseEntity<NflPlayerWeeklyStatsDto> weeklyPlayerStats(@PathVariable int week, @PathVariable int playerId){

        return repo.getPlayerFullWeeklyStats(week, playerId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());

    }
}
