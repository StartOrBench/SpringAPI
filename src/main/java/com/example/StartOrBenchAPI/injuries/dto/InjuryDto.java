package com.example.StartOrBenchAPI.injuries.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record InjuryDto(
        @JsonProperty("injury_id") @JsonAlias("injuryId") @NotNull Long injuryId,
        @JsonProperty("player_id") @JsonAlias("playerId") @NotNull UUID playerId,
        @JsonProperty("status") @NotNull String status,
        @JsonProperty("short_news") @JsonAlias("shortNews") String shortNews,
        @JsonProperty("long_news") @JsonAlias("longNews") String longNews,
        @JsonProperty("source") String source
        ) {
}
