package com.example.StartOrBenchAPI.thirdparty.dto;

/**
 * One regular-season game of a third-party league, by the provider's team ids. awayTeamId (and awayPoints) is null on
 * a bye. Points are the provider's totals; finished says the provider has closed the game, so they can be stored as its
 * result.
 */
public record ImportedGameDto(int week, int homeTeamId, Integer awayTeamId, double homePoints, Double awayPoints,
                              boolean finished) {
}
