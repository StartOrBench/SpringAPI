package com.example.StartOrBenchAPI.stats.weekly;

import com.example.StartOrBenchAPI.stats.weekly.dto.NflWeeklyStatsLeadersDto;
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
   // add endpoints

    @GetMapping("/{week}/top_five")
    public ResponseEntity<List<NflWeeklyStatsLeadersDto>> topFiveByWeek(@PathVariable int week){
        try{
            List<NflWeeklyStatsLeadersDto> topPlayers = repo.topFivePerformers(week);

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
}
