package com.example.StartOrBenchAPI.fantasy.rosters.dto;

import java.util.UUID;

public record FantasyRosterDto(
        int id,
        UUID rosterId,
        UUID playerId,
        UUID defId,
        boolean is_starter,
        java.time.OffsetDateTime createdAt,
        java.time.OffsetDateTime updatedAt,
        String teamAbbr
) {}
