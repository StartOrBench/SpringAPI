package com.example.StartOrBenchAPI.fantasy.rosters.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/** One player on one roster, as sent by the third-party fantasy pipeline (snake_case keys). */
public record RosterUpdateDto(
    @JsonProperty("roster_id")          @NotNull UUID rosterId,
    @JsonProperty("player_id")          UUID playerId,
    @JsonProperty("def_id")             UUID defId,
    @JsonProperty("is_starter")         @NotNull Boolean isStarter
) {}