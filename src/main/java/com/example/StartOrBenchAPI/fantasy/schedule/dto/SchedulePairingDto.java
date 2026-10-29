package com.example.StartOrBenchAPI.fantasy.schedule.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/** One game of an imported league's week, as the provider pairs it. away is null for a bye. */
public record SchedulePairingDto(
        @NotNull @JsonAlias("league_id") Long leagueId,
        @NotNull Integer season,
        @NotNull @Min(1) @Max(18) Integer week,
        @NotNull UUID home,
        UUID away
) {
}
