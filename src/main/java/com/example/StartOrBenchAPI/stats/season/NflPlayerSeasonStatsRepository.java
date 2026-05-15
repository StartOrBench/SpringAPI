package com.example.StartOrBenchAPI.stats.season;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class NflPlayerSeasonStatsRepository {
    private final JdbcTemplate jdbc;

    public NflPlayerSeasonStatsRepository(JdbcTemplate jdbc){
        this.jdbc = jdbc;
    }
}
