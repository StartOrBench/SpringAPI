package com.example.StartOrBenchAPI.fantasy.rosters.dto;

import org.springframework.jdbc.core.RowMapper;

import java.time.OffsetDateTime;
import java.util.UUID;

/** A single roster slot joined with the player (or defense) it holds, for a specific user + league. */
public record RosterPlayerDto(
        int id,
        UUID rosterId,
        UUID playerId,
        UUID defId,
        boolean isStarter,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        String playerName,
        String position,
        String teamAbbr
) {
    public static final RowMapper<RosterPlayerDto> ROW_MAPPER = (rs, rowNum) ->
            new RosterPlayerDto(
                    rs.getInt("id"),
                    (UUID) rs.getObject("roster_id"),
                    (UUID) rs.getObject("player_id"),
                    (UUID) rs.getObject("def_id"),
                    rs.getBoolean("is_starter"),
                    rs.getObject("created_at", OffsetDateTime.class),
                    rs.getObject("updated_at", OffsetDateTime.class),
                    rs.getString("player_name"),
                    rs.getString("position"),
                    rs.getString("team_abbr")
            );
}
