package com.example.StartOrBenchAPI.stats.weekly;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/stats/weekly")
public class NflPlayerWeeklyStatsController {
    private final NflPlayerWeeklyStatsRepo repo;

    public NflPlayerWeeklyStatsController(NflPlayerWeeklyStatsRepo repo){
        this.repo = repo;
    }
   // add endpoints
}
