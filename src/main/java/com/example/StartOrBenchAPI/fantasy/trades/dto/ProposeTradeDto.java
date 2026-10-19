package com.example.StartOrBenchAPI.fantasy.trades.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * A trade offer from the caller's own team in the league to recipientTeamId. give is what the caller's team
 * sends; receive is what it asks for in return. At least one asset in total; a side may be empty.
 */
public record ProposeTradeDto(
        @NotNull UUID recipientTeamId,
        TradeAssetsDto give,
        TradeAssetsDto receive,
        @Size(max = 500) String message
) {
    public TradeAssetsDto giveOrEmpty() {
        return give == null ? new TradeAssetsDto(null, null) : give;
    }

    public TradeAssetsDto receiveOrEmpty() {
        return receive == null ? new TradeAssetsDto(null, null) : receive;
    }
}
