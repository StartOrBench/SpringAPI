package com.example.StartOrBenchAPI.nflPlayers.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Represents a single NFL player summarized for quick view or caching for searchbar prediction
 */
public record NflPlayerSummaryDto(
        UUID id,
        String name,
        String Position,
        BigDecimal avgFantasyPoints,
        BigDecimal totalFantasyPoints,
        BigDecimal projectedPoints,
        BigDecimal previousWeekPoints
) {}
