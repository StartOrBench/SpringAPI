package com.example.StartOrBenchAPI.fantasy.settlement.dto;

import java.util.List;

/**
 * Outcome of a settle call. GAMES_NOT_FINAL and STATS_NOT_FINAL mean "try again later"; ERROR (or any reason the
 * caller doesn't know) is unexpected. Only ids, numbers and reason codes.
 */
public record SettleResponse(List<Settled> settled, List<Skipped> skipped) {
    public record Settled(long leagueId, int week, int newCurrentWeek, String leagueStatus) {}

    public record Skipped(long leagueId, String reason) {}
}
