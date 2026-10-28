package com.example.StartOrBenchAPI.fantasy.season.dto;

import java.math.BigDecimal;
import java.util.UUID;

/** One row of a league's standings; rank starts at 1 and is never shared (ties are broken by points, then team id). */
public record StandingDto(
        int rank,
        UUID teamId,
        String teamName,
        int wins,
        int losses,
        int ties,
        BigDecimal pointsFor,
        BigDecimal pointsAgainst
) {}
