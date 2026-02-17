package com.example.StartOrBenchAPI.teams;

import com.example.StartOrBenchAPI.players.dto.PlayerDto;
import com.example.StartOrBenchAPI.teams.dto.TeamDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class TeamRepository {
    private final JdbcTemplate jdbc;

    public TeamRepository(JdbcTemplate jdbc){
        this.jdbc = jdbc;
    }

    private static final RowMapper<TeamDto> TEAM_MAPPER = (rs, rowNum) ->
            new TeamDto(

            );

    public Optional<PlayerDto> findById(UUID id){
        List<TeamDto> results = jdbc.query("", TEAM_MAPPER, id);
        return results.stream().findFirst();
    };
}
