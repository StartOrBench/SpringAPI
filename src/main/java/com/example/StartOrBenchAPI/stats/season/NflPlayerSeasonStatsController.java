package com.example.StartOrBenchAPI.stats.season;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/stats/season")
public class NflPlayerSeasonStatsController {
    private final NflPlayerSeasonStatsRepo repo;

    public NflPlayerSeasonStatsController(NflPlayerSeasonStatsRepo repo){
        this.repo = repo;
    }
    // add endpoints
}
