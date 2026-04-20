package com.example.StartOrBenchAPI.fantasy.leagues;

import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class FantasyLeagueRepository {
    private final JdbcTemplate jdbc;

    public FantasyLeagueRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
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
        List<FantasyLeagueDto> results = jdbc.query(
                """
                SELECT
                  league_id, season, league_name, roster_size, num_teams,
                  league_rules, draft_id, created_at, updated_at
                FROM leagues
                WHERE league_id = ?
                """,
                LEAGUE_MAPPER,
                leagueId
        );
        return results.stream().findFirst();
    }
}
