package com.example.StartOrBenchAPI.fantasy.teamsinfo.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

/** One team's weekly standings, as sent by the third-party fantasy pipeline (snake_case keys). */
public record TeamStandingsDto(
        @JsonProperty("league_id")        @NotNull Long leagueId,
        @JsonProperty("provider_team_id") @NotNull Integer providerTeamId,
        @JsonProperty("team_name")        @NotBlank String teamName,
        @JsonProperty("owner_name")       @NotBlank String ownerName,
        @NotNull @PositiveOrZero Integer wins,
        @NotNull @PositiveOrZero Integer losses,
        @JsonProperty("tot_points")       @NotNull @PositiveOrZero BigDecimal totPoints,
        @JsonProperty("current_week")     @Positive Integer currentWeek
) {}
