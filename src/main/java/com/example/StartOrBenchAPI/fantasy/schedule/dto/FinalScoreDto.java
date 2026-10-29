package com.example.StartOrBenchAPI.fantasy.schedule.dto;

import java.math.BigDecimal;
import java.util.UUID;

/** A finished game's points, found by week and home team. awayPoints is null on a bye. */
public record FinalScoreDto(int week, UUID home, BigDecimal homePoints, BigDecimal awayPoints) {
}
