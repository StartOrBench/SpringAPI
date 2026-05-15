package com.example.StartOrBenchAPI.fantasy.leagues;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class FantasyLeagueRepository {
    private final JdbcTemplate jdbc;
    private final SqlLoader sqlLoader;

    public FantasyLeagueRepository(JdbcTemplate jdbc, SqlLoader sqlLoader) {
        this.jdbc = jdbc;
        this.sqlLoader = sqlLoader;
    }

    private static final RowMapper<FantasyLeagueDto> LEAGUE_MAPPER = (rs, rowNum) ->
            new FantasyLeagueDto(
                    (Integer) rs.getObject("league_id"),
                    (Integer) rs.getObject("season"),
                    rs.getString("league_name"),
                    (Integer) rs.getObject("roster_size"),
                    (Integer) rs.getObject("num_teams"),
                    (Integer) rs.getObject("league_rules"),
                    (Integer) rs.getObject("draft_id"),
                    rs.getTimestamp("created_at"),
                    rs.getTimestamp("updated_at")
            );

    public Optional<FantasyLeagueDto> findById(Integer leagueId) {
        String sql = sqlLoader.load("/fantasy/leagues/findById.sql");
        return jdbc.query(sql, LEAGUE_MAPPER, leagueId)
               .stream().findFirst();
    }
}
