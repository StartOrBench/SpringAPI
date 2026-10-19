package com.example.StartOrBenchAPI.fantasy.draft.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

/** Every team in the league, first-round pick first. */
public record SetDraftOrderDto(@NotEmpty List<@NotNull UUID> teamIds) {}
