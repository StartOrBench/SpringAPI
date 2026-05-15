package com.example.StartOrBenchAPI.stats.weekly.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record NflWeeklyStatsLeadersDto(
        UUID playerId,
        String fullName,
        String position,
        String team,
        BigDecimal fantasyPoints,
        BigDecimal avgFantasyPoints,
        BigDecimal totalFantasyPoints,
        BigDecimal prevWeekPoints
) {}