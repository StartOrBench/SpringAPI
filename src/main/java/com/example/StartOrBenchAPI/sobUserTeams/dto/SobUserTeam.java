package com.example.StartOrBenchAPI.sobUserTeams.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

public record SobUserTeam(
        UUID userTeamId,
        UUID sobUserId,
        Long leagueId,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {}
