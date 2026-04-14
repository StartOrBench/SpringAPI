package com.example.StartOrBenchAPI.fantasyLeagues.dto;

import java.sql.Timestamp;

public record FantasyLeagueDto(
        Integer leagueId,
        Integer season,
        String leagueName,
        Integer rosterSize,
        Integer numTeams,
        Integer leagueRules,
        Integer draftId,
        Timestamp createdAt,
        Timestamp updatedAt
) {}
