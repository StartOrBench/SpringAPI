package com.example.StartOrBenchAPI.fantasy.trades;


import com.example.StartOrBenchAPI.config.SqlLoader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class TradesRepository {
    private final JdbcTemplate jdbc;
    private final SqlLoader sqlLoader;

    public TradesRepository(JdbcTemplate jdbc, SqlLoader sqlLoader){
        this.jdbc = jdbc;
        this.sqlLoader = sqlLoader;
    }

    // Create trade Request in db

    // update trade request in db

    // delete trade
    // TODO
}
