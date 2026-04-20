package com.example.StartOrBenchAPI.stats.weekly.dto;

import java.math.BigDecimal;

public record NflWeeklyStatsLeadersDto(
        String full_name,
        String position,
        String team,
        BigDecimal fantasy_points_ppr
) {}