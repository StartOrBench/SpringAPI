package com.example.StartOrBenchAPI.nflPlayers.dto;

import java.util.UUID;

public record NflPlayerSummaryDto(
        UUID id,
        String name,
        String Position
) {}
