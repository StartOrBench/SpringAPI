package com.example.StartOrBenchAPI.league.dto;

import java.sql.Timestamp;

public record LeagueDto(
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
