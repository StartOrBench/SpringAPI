package com.example.StartOrBenchAPI.nflplayers.dto;

import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Represents a single NFL player summarized for quick view or caching for searchbar prediction
 */
public record NflPlayerSummaryDto(
        UUID id,
        String name,
        String position,
        BigDecimal avgFantasyPoints,
        BigDecimal totalFantasyPoints,
        BigDecimal projectedPoints,
        BigDecimal previousWeekPoints,
        // Null when the player has no row in nfl_player_injuries (i.e. not on the injury report).
        String injuryStatus
) {
    public static final RowMapper<NflPlayerSummaryDto> ROW_MAPPER = (rs, rowNum) ->
            new NflPlayerSummaryDto(
                    UUID.fromString(rs.getString("player_id")),
                    rs.getString("full_name"),
                    rs.getString("position"),
                    rs.getBigDecimal("avg_fantasy_points"),
                    rs.getBigDecimal("total_fantasy_points"),
                    rs.getBigDecimal("projected_fantasy_points"),
                    rs.getBigDecimal("prev_week_fantasy_points"),
                    rs.getString("injury_status")
            );
}
