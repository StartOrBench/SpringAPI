package com.example.StartOrBenchAPI.fantasy.teamsinfo.dto;

import java.util.UUID;

public record FantasyTeamInfoDto(
        UUID userTeamId,
        UUID userId,
        Long leagueId,
        int totPoints,
        int wins,
        int losses,
        String teamName,
        String ownerName
) {}
