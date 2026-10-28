package com.example.StartOrBenchAPI.fantasy.season.dto;

import java.util.List;

/** A league week's games. week is null only for a league that has no schedule yet and was asked for no week. */
public record MatchupsDto(Long leagueId, Integer week, List<MatchupDto> matchups) {}
