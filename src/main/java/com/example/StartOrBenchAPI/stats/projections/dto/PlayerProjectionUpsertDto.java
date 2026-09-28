package com.example.StartOrBenchAPI.stats.projections.dto;

import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * One row of a projection batch write. At least one of projPoints/actualPoints must be present —
 * a call can set next week's prediction, record a past week's actual outcome, or both, and the
 * upsert only overwrites the fields it's given (see sql/upserts/nfl_player_projections.sql).
 */
public record PlayerProjectionUpsertDto(
        @NotNull UUID playerId,
        @NotNull Integer season,
        @NotNull Integer week,
        BigDecimal projPoints,
        BigDecimal actualPoints
) {
}
