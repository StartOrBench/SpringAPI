package com.example.StartOrBenchAPI.fantasy.trades.dto;

import java.util.List;
import java.util.UUID;

/** Players (QB/RB/WR/TE/K) and team defenses on one side of a trade. Either list may be omitted. */
public record TradeAssetsDto(List<UUID> playerIds, List<UUID> defIds) {
    public List<UUID> players() {
        return playerIds == null ? List.of() : playerIds;
    }

    public List<UUID> defs() {
        return defIds == null ? List.of() : defIds;
    }
}
