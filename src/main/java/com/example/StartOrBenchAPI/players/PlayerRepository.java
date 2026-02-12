package com.example.StartOrBenchAPI.players;

import com.example.StartOrBenchAPI.players.dto.PlayerDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class PlayerRepository {
    private final JdbcTemplate jdbc;

    public PlayerRepository(JdbcTemplate jdbc){
        this.jdbc = jdbc;
    }

    private static final RowMapper<PlayerDto> PLAYER_MAPPER = (rs, rowNum) ->
            new PlayerDto(
                    rs.getObject("player_id", UUID.class),
                    rs.getString("name"),
                    rs.getString("team"),
                    rs.getString("position")
            );
    public Optional<PlayerDto> findById(UUID id){
        List<PlayerDto> results = jdbc.query(
                "SELECT player_id, name, team, position FROM players WHERE player_id = ?",
                PLAYER_MAPPER,
                id
        );
        return results.stream().findFirst();
    }

    public List<PlayerDto> findByName(String name) {
        return jdbc.query(
                "SELECT player_id, name, team, position FROM players WHERE LOWER(name) = LOWER(?)",
                PLAYER_MAPPER,
                name
        );
    }
}
