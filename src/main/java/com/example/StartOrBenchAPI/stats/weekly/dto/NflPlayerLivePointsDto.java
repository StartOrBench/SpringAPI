package com.example.StartOrBenchAPI.stats.weekly.dto;

import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
import java.util.UUID;

/** A player's live fantasy point total for one week (nfl_player_weekly_stats), for the live ticker's point sum. */
public record NflPlayerLivePointsDto(UUID playerId, BigDecimal fantasyPointsPpr) {
    public static final RowMapper<NflPlayerLivePointsDto> ROW_MAPPER = (rs, rowNum) ->
            new NflPlayerLivePointsDto(
                    rs.getObject("player_id", UUID.class),
                    rs.getBigDecimal("fantasy_points_ppr")
            );
}
