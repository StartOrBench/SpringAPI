package com.example.StartOrBenchAPI.stats.weekly.dto;

import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
import java.util.UUID;

public record NflWeeklyStatsSimplifiedDto(
        UUID playerId,
        String fullName,
        String position,
        String team,
        BigDecimal fantasyPoints,
        BigDecimal avgFantasyPoints,
        BigDecimal totalFantasyPoints,
        BigDecimal prevWeekPoints,
        String headshotUrl
) {
    public static final RowMapper<NflWeeklyStatsSimplifiedDto> ROW_MAPPER = (rs, rowNum) ->
            new NflWeeklyStatsSimplifiedDto(
                    rs.getObject("player_id", UUID.class),
                    rs.getString("full_name"),
                    rs.getString("position"),
                    rs.getString("team"),
                    rs.getBigDecimal("fantasy_points"),
                    rs.getBigDecimal("avg_fantasy_points"),
                    rs.getBigDecimal("total_fantasy_points"),
                    rs.getBigDecimal("prev_week_fantasy_points"),
                    rs.getString("headshot_url")
            );
}