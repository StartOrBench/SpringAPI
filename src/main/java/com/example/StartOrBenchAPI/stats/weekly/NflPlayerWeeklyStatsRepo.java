package com.example.StartOrBenchAPI.stats.weekly;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class NflPlayerWeeklyStatsRepo {
    private final JdbcTemplate jdbc;

    public NflPlayerWeeklyStatsRepo(JdbcTemplate jdbc){
        this.jdbc = jdbc;
    }

   // Add Row Mapper
}
