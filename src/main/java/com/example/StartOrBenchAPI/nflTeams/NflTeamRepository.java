package com.example.StartOrBenchAPI.nflTeams;

import com.example.StartOrBenchAPI.nflTeams.dto.NflTeamDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Data access for the {@code nfl_teams} table.
 */
@Repository
public class NflTeamRepository {
    private final JdbcTemplate jdbc;

    public NflTeamRepository(JdbcTemplate jdbc){
        this.jdbc = jdbc;
    }

    private static final RowMapper<NflTeamDto> NFL_TEAM_MAPPER = (rs, rowNum) ->
            new NflTeamDto(
                    rs.getString("team_key"),
                    (Integer) rs.getObject("team_id"),
                    rs.getString("city"),
                    rs.getString("nickname"),
                    rs.getString("full_name"),
                    rs.getString("conference"),
                    rs.getString("division"),
                    (Integer) rs.getObject("bye_week"),
                    rs.getString("head_coach"),
                    rs.getString("off_coord"),
                    rs.getString("def_coord"),
                    rs.getString("st_coord"),
                    rs.getString("off_scheme"),
                    rs.getString("def_scheme"),
                    rs.getString("color1"),
                    rs.getString("color2"),
                    rs.getString("color3"),
                    rs.getString("color4"),
                    rs.getString("logo_url")
            );

    /** Returns the team with the given key (e.g. "KC"), or empty if not found. */
    public Optional<NflTeamDto> findByTeamKey(String teamKey) {
        List<NflTeamDto> results = jdbc.query(
                """
                SELECT
                  team_key, team_id, city, nickname, full_name,
                  conference, division, bye_week,
                  head_coach, off_coord, def_coord, st_coord,
                  off_scheme, def_scheme,
                  color1, color2, color3, color4,
                  logo_url
                FROM nfl_teams
                WHERE team_key = ?
                """,
                NFL_TEAM_MAPPER,
                teamKey
        );

        return results.stream().findFirst();
    }

}
