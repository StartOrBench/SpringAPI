package com.example.StartOrBenchAPI.stats.season.dto;

import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * One player's or defense's current regular-season fantasy line (PPR, kickers computed), the same numbers
 * player search returns; exactly one id is set. projectedPoints is always null for a defense.
 */
public record SeasonFantasySummaryDto(
        UUID playerId,
        UUID defId,
        BigDecimal avgFantasyPoints,
        BigDecimal totalFantasyPoints,
        BigDecimal projectedPoints,
        BigDecimal previousWeekPoints
) {
    public static final RowMapper<SeasonFantasySummaryDto> ROW_MAPPER = (rs, rowNum) -> new SeasonFantasySummaryDto(
            rs.getObject("player_id", UUID.class),
            rs.getObject("def_id", UUID.class),
            rs.getBigDecimal("avg_fantasy_points"),
            rs.getBigDecimal("total_fantasy_points"),
            rs.getBigDecimal("projected_fantasy_points"),
            rs.getBigDecimal("prev_week_fantasy_points"));
}
