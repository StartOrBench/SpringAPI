package com.example.StartOrBenchAPI.stats.season;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class NflPlayerSeasonStatsRepo {
    private final JdbcTemplate jdbc;

    public NflPlayerSeasonStatsRepo(JdbcTemplate jdbc){
        this.jdbc = jdbc;
    }
}
