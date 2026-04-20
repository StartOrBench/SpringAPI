package com.example.StartOrBenchAPI.stats.season.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record NflPlayerSeasonStatsDto(

        // Identity
        UUID playerId,
        String team,
        int season,
        int games,

        // Passing
        int completions,
        int attempts,
        int passingYards,
        int passingTds,
        int interceptions,
        int sacks,
        int sackYards,
        int sackFumbles,
        int sackFumblesLost,
        int passingAirYards,
        int passingYardsAfterCatch,
        int passingFirstDowns,
        BigDecimal passingEpa,
        int passing2ptConversions,
        BigDecimal pacr,
        BigDecimal dakota,

        // Rushing
        int carries,
        int rushingYards,
        int rushingTds,
        int rushingFumbles,
        int rushingFumblesLost,
        int rushingFirstDowns,
        BigDecimal rushingEpa,
        int rushing2ptConversions,

        // Receiving
        int receptions,
        int targets,
        int receivingYards,
        int receivingTds,
        int receivingFumbles,
        int receivingFumblesLost,
        int receivingAirYards,
        int receivingYardsAfterCatch,
        int receivingFirstDowns,
        BigDecimal receivingEpa,
        int receiving2ptConversions,
        BigDecimal racr,
        BigDecimal wopr,

        // Fantasy & shares
        int specialTeamsTds,
        BigDecimal fantasyPoints,
        BigDecimal fantasyPointsPpr,
        BigDecimal targetShare,
        BigDecimal airYardsShare,
        BigDecimal yacShare,
        BigDecimal receivingYardsShare,
        BigDecimal receivingTdsShare,
        BigDecimal receivingFirstDownShare,
        BigDecimal dom,
        BigDecimal fantasyPprShare

) {}