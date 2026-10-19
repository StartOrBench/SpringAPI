package com.example.StartOrBenchAPI.fantasy.trades;

import java.util.UUID;

/** A player or defense (exactly one of playerId / defId) that fromTeamId gives up in a trade. */
public record NewTradeItem(UUID fromTeamId, UUID playerId, UUID defId) {}
