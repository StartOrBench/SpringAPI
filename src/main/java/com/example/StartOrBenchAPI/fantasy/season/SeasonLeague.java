package com.example.StartOrBenchAPI.fantasy.season;

import com.fasterxml.jackson.databind.JsonNode;

/** The season-related columns of a league. status is null for imported leagues. */
public record SeasonLeague(
        Long leagueId,
        String provider,
        String status,
        int season,
        int numTeams,
        Integer numWeeks,
        Integer startWeek,
        Integer currentWeek,
        JsonNode leagueRules
) {}
