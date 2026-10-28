package com.example.StartOrBenchAPI.fantasy.season.dto;

/** Where a league's season stands: returned by the schedule-generation retry. */
public record SeasonDto(Long leagueId, String status, Integer startWeek, Integer numWeeks, Integer currentWeek) {}
