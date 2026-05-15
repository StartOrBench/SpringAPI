package com.example.StartOrBenchAPI.stats.season;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/stats/season")
public class NflPlayerSeasonStatsController {
    private final NflPlayerSeasonStatsRepository repo;

    public NflPlayerSeasonStatsController(NflPlayerSeasonStatsRepository repo){
        this.repo = repo;
    }
    // add endpoints
}
