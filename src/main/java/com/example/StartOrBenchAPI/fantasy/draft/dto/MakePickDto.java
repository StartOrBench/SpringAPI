package com.example.StartOrBenchAPI.fantasy.draft.dto;

import java.util.UUID;

/** Exactly one of playerId (a QB/RB/WR/TE/K) or defId (a team defense) must be sent. */
public record MakePickDto(UUID playerId, UUID defId) {}
