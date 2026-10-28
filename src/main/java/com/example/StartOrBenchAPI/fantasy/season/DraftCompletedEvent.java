package com.example.StartOrBenchAPI.fantasy.season;

/** Published inside the transaction of the final draft pick; the season starts only once that transaction commits. */
public record DraftCompletedEvent(Long leagueId) {}
