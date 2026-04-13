package com.example.StartOrBenchAPI.userTeamsRosters.dto;

import java.util.UUID;

public record UserTeamRoster (
        int id,
        UUID rosterId,
        UUID playerId,
        UUID defId,
        java.time.OffsetDateTime createdAt,
        java.time.OffsetDateTime updatedAt
){}
