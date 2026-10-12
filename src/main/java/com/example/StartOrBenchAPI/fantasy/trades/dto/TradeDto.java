package com.example.StartOrBenchAPI.fantasy.trades.dto;

import com.example.StartOrBenchAPI.fantasy.trades.TradeStatus;
import org.springframework.jdbc.core.RowMapper;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * A trade between two teams of a league. Each item says which team gives it up: the proposer's items go to the
 * recipient and the recipient's go to the proposer. respondedAt is when it was accepted, declined or cancelled.
 */
public record TradeDto(
        UUID tradeId,
        Long leagueId,
        UUID proposerTeamId,
        String proposerTeamName,
        UUID recipientTeamId,
        String recipientTeamName,
        TradeStatus status,
        String message,
        OffsetDateTime createdAt,
        OffsetDateTime respondedAt,
        OffsetDateTime reversedAt,
        List<TradeItemDto> items
) {
    /** Reads the trade header; items are loaded separately and attached with withItems. */
    public static final RowMapper<TradeDto> ROW_MAPPER = (rs, rowNum) ->
            new TradeDto(
                    rs.getObject("trade_id", UUID.class),
                    rs.getLong("league_id"),
                    rs.getObject("proposer_team_id", UUID.class),
                    rs.getString("proposer_team_name"),
                    rs.getObject("recipient_team_id", UUID.class),
                    rs.getString("recipient_team_name"),
                    TradeStatus.valueOf(rs.getString("status")),
                    rs.getString("message"),
                    rs.getObject("created_at", OffsetDateTime.class),
                    rs.getObject("responded_at", OffsetDateTime.class),
                    rs.getObject("reversed_at", OffsetDateTime.class),
                    List.of()
            );

    public TradeDto withItems(List<TradeItemDto> items) {
        return new TradeDto(tradeId, leagueId, proposerTeamId, proposerTeamName, recipientTeamId, recipientTeamName,
                status, message, createdAt, respondedAt, reversedAt, items);
    }
}
