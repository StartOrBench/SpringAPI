package com.example.StartOrBenchAPI.fantasy.trades.dto;

import java.util.UUID;

/** One player or defense in a trade and the team that gives it up. */
public record TradeItemDto(UUID fromTeamId, UUID playerId, UUID defId, String name, String position) {}
