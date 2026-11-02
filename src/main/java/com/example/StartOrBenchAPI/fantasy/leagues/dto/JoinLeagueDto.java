package com.example.StartOrBenchAPI.fantasy.leagues.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body for POST /fantasy/leagues/join: the shareable code and a name for the new team. */
public record JoinLeagueDto(
        @NotBlank String code,
        @NotBlank @Size(max = 255) String teamName
) {}
