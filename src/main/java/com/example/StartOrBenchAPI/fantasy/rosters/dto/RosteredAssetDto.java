package com.example.StartOrBenchAPI.fantasy.rosters.dto;

import org.springframework.jdbc.core.RowMapper;

import java.util.UUID;

/** A player or defense on some team's roster in a league; exactly one id is set. */
public record RosteredAssetDto(UUID playerId, UUID defId, UUID rosterId) {
    public static final RowMapper<RosteredAssetDto> ROW_MAPPER = (rs, rowNum) -> new RosteredAssetDto(
            rs.getObject("player_id", UUID.class),
            rs.getObject("def_id", UUID.class),
            rs.getObject("roster_id", UUID.class));
}
