package com.example.StartOrBenchAPI.fantasy.leagues.dto;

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