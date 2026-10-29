package com.example.StartOrBenchAPI.thirdparty.dto;

/** One regular-season game of a third-party league, by the provider's team ids. awayTeamId is null on a bye. */
public record ImportedGameDto(int week, int homeTeamId, Integer awayTeamId) {
}
