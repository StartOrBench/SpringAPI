package com.example.StartOrBenchAPI.nflPlayers.dto;

import java.util.UUID;

/**
 * Represents a single NFL player summarized for quick view or caching for searchbar prediction
 */
public record NflPlayerSummaryDto(
        UUID id,
        String name,
        String Position
) {}
