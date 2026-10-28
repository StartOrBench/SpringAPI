package com.example.StartOrBenchAPI.fantasy.rosters.dto;

import org.springframework.jdbc.core.RowMapper;

import java.time.OffsetDateTime;
import java.util.UUID;

public record FantasyRosterDto(
        int id,
        UUID rosterId,
        UUID playerId,
        UUID defId,
        boolean isStarter,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        String teamAbbr,
        String logoUrl
) {
    public static final RowMapper<FantasyRosterDto> ROW_MAPPER = (rs, rowNum) ->
            new FantasyRosterDto(
                    rs.getInt("id"),
                    (UUID) rs.getObject("roster_id"),
                    (UUID) rs.getObject("player_id"),
                    (UUID) rs.getObject("def_id"),
                    rs.getBoolean("is_starter"),
                    rs.getObject("created_at", OffsetDateTime.class),
                    rs.getObject("updated_at", OffsetDateTime.class),
                    rs.getString("team_abbr"),
                    rs.getString("logo_url")
            );
}
