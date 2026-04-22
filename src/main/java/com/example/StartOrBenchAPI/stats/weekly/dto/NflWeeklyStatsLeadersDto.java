package com.example.StartOrBenchAPI.stats.weekly.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record NflWeeklyStatsLeadersDto(
        UUID player_id,
        String fullName,
        String position,
        String team,
        BigDecimal fantasyPoints,
        BigDecimal avgFantasyPoints,
        BigDecimal totalFantasyPoints,
        BigDecimal prevWeekPoints
) {}