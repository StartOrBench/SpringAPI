package com.example.StartOrBenchAPI.nflplayers.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Represents a single NFL player summarized for quick view or caching for searchbar prediction
 */
public record NflPlayerSummaryDto(
        UUID id,
        String name,
        String position,
        BigDecimal avgFantasyPoints,
        BigDecimal totalFantasyPoints,
        BigDecimal projectedPoints,
        BigDecimal previousWeekPoints
) {}
