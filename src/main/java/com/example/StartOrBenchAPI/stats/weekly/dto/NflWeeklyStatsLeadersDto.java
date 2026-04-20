package com.example.StartOrBenchAPI.stats.weekly.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record NflWeeklyStatsLeadersDto(
        UUID id,
        String fullName,
        String position,
        String team,
        BigDecimal projectedPoints,
        int totalFantasyPoints,
        BigDecimal previousWeekPoints
) {}