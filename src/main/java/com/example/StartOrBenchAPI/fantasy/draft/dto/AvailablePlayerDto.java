package com.example.StartOrBenchAPI.fantasy.draft.dto;

import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * A draftable player or defense. lastSeasonPoints is null for rookies and for defenses.
 * injuryStatus is always null for a defense, which has no injury report.
 */
public record AvailablePlayerDto(
        UUID playerId,
        UUID defId,
        String name,
        String position,
        String team,
        BigDecimal lastSeasonPoints,
        String injuryStatus
) {
    public static final RowMapper<AvailablePlayerDto> ROW_MAPPER = (rs, rowNum) ->
            new AvailablePlayerDto(
                    rs.getObject("player_id", UUID.class),
                    rs.getObject("def_id", UUID.class),
                    rs.getString("name"),
                    rs.getString("position"),
                    rs.getString("team"),
                    rs.getBigDecimal("points"),
                    rs.getString("injury_status")
            );
}
