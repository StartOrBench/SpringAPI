package com.example.StartOrBenchAPI.fantasy.leagues.dto;

import com.example.StartOrBenchAPI.fantasy.ruleset.enums.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CreateLeagueDto(
        @NotBlank String leagueName,
        @NotNull @Positive Integer season,
        @NotNull @Positive Integer numTeams,
        @NotBlank String commissionerTeamNames,

        @NotNull Visibility visibility,
        @NotNull JoinPolicy joinPolicy,

        @NotNull RosterPreset rosterPreset,
        @NotNull ScoringPreset scoringPreset
) {}
