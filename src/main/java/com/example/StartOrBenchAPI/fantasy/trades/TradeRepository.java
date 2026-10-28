package com.example.StartOrBenchAPI.fantasy.trades;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.trades.dto.TradeDto;
import com.example.StartOrBenchAPI.fantasy.trades.dto.TradeItemDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Data access for trades, their items, and the roster entries a trade moves. */
@Repository
public class TradeRepository {
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate namedJdbc;
    private final SqlLoader sqlLoader;

    public TradeRepository(JdbcTemplate jdbc, NamedParameterJdbcTemplate namedJdbc, SqlLoader sqlLoader) {
        this.jdbc = jdbc;
        this.namedJdbc = namedJdbc;
        this.sqlLoader = sqlLoader;
    }

    /** A trade item together with the trade it belongs to, as read from the items query. */
    record ItemRow(UUID tradeId, TradeItemDto item) {}

    /** Creates a PENDING trade and returns its id. */
    public UUID insertTrade(Long leagueId, UUID proposerTeamId, UUID recipientTeamId, UUID proposedBy, String message) {
        String sql = sqlLoader.load("/fantasy/trades/insertTrade.sql");
        return jdbc.queryForObject(sql, UUID.class, leagueId, proposerTeamId, recipientTeamId, proposedBy, message);
    }

    public void insertItems(UUID tradeId, List<NewTradeItem> items) {
        String sql = sqlLoader.load("/fantasy/trades/insertItem.sql");
        List<Object[]> rows = items.stream()
                .map(i -> new Object[]{tradeId, i.fromTeamId(), i.playerId(), i.defId()})
                .toList();
        jdbc.batchUpdate(sql, rows);
    }

    /** The trade with its items, or empty if it doesn't exist. */
    public Optional<TradeDto> findById(UUID tradeId) {
        String sql = sqlLoader.load("/fantasy/trades/findById.sql");
        return jdbc.query(sql, TradeDto.ROW_MAPPER, tradeId).stream().findFirst().map(this::withItems);
    }

    /** Like findById but row-locks the trade until the surrounding transaction ends. */
    public Optional<TradeDto> lockById(UUID tradeId) {
        String sql = sqlLoader.load("/fantasy/trades/lockById.sql");
        return jdbc.query(sql, TradeDto.ROW_MAPPER, tradeId).stream().findFirst().map(this::withItems);
    }

    /**
     * A page of the league's trades, newest first, optionally only those with the given status.
     * Throws IllegalArgumentException if page or size are out of range.
     */
    public List<TradeDto> findByLeague(Long leagueId, TradeStatus status, int page, int size) {
        if (page < 0) throw new IllegalArgumentException("Page must be >= 0");
        if (size <= 0 || size > 100) throw new IllegalArgumentException("Size must be between 1 and 100");

        String sql = sqlLoader.load("/fantasy/trades/findByLeague.sql");
        String statusName = status == null ? null : status.name();
        List<TradeDto> trades = jdbc.query(sql, TradeDto.ROW_MAPPER, leagueId, statusName, statusName, size, page * size);
        return withItems(trades);
    }

    /** Roster entries of the two teams. */
    public List<RosterEntryRef> findRosterEntries(UUID teamA, UUID teamB) {
        String sql = sqlLoader.load("/fantasy/trades/rosterEntries.sql");
        return jdbc.query(sql, RosterEntryRef.ROW_MAPPER, teamA, teamB);
    }

    /** Roster entries of the two teams, row-locked until the surrounding transaction ends. */
    public List<RosterEntryRef> lockRosterEntries(UUID teamA, UUID teamB) {
        String sql = sqlLoader.load("/fantasy/trades/lockRosterEntries.sql");
        return jdbc.query(sql, RosterEntryRef.ROW_MAPPER, teamA, teamB);
    }

    /** Moves the roster entries (fantasy_rosters.id) to toTeam, on the bench. */
    public void moveEntries(UUID toTeam, List<Integer> entryIds) {
        if (entryIds.isEmpty()) {
            return;
        }
        String sql = sqlLoader.load("/fantasy/trades/moveEntries.sql");
        namedJdbc.update(sql, new MapSqlParameterSource().addValue("toTeam", toTeam).addValue("ids", entryIds));
    }

    /** Moves a PENDING trade to ACCEPTED, DECLINED or CANCELLED and stamps responded_at. */
    public void markResponded(UUID tradeId, TradeStatus status) {
        String sql = sqlLoader.load("/fantasy/trades/setResponded.sql");
        jdbc.update(sql, status.name(), tradeId);
    }

    /** Moves a still-PENDING trade to EXPIRED; returns false if it was no longer pending. */
    public boolean markExpired(UUID tradeId) {
        return jdbc.update(sqlLoader.load("/fantasy/trades/setExpired.sql"), tradeId) > 0;
    }

    /** Ids of the league's PENDING trades, oldest first. */
    public List<UUID> findPendingIds(Long leagueId) {
        return jdbc.queryForList(sqlLoader.load("/fantasy/trades/pendingIds.sql"), UUID.class, leagueId);
    }

    public void markReversed(UUID tradeId, UUID reversedBy) {
        String sql = sqlLoader.load("/fantasy/trades/setReversed.sql");
        jdbc.update(sql, reversedBy, tradeId);
    }

    /** The most recent accepted trade after this one that moved any of its players or defenses, if any. */
    public Optional<UUID> findLaterTrade(UUID tradeId) {
        String sql = sqlLoader.load("/fantasy/trades/findLaterTrade.sql");
        return jdbc.queryForList(sql, UUID.class, tradeId).stream().findFirst();
    }

    private TradeDto withItems(TradeDto trade) {
        return withItems(List.of(trade)).get(0);
    }

    private List<TradeDto> withItems(List<TradeDto> trades) {
        if (trades.isEmpty()) {
            return trades;
        }
        String sql = sqlLoader.load("/fantasy/trades/findItems.sql");
        List<UUID> ids = trades.stream().map(TradeDto::tradeId).toList();

        List<ItemRow> rows = namedJdbc.query(sql, new MapSqlParameterSource("ids", ids), (rs, rowNum) ->
                new ItemRow(rs.getObject("trade_id", UUID.class), new TradeItemDto(
                        rs.getObject("from_team_id", UUID.class),
                        rs.getObject("player_id", UUID.class),
                        rs.getObject("def_id", UUID.class),
                        rs.getString("name"),
                        rs.getString("position"))));

        Map<UUID, List<TradeItemDto>> byTrade = new HashMap<>();
        for (ItemRow row : rows) {
            byTrade.computeIfAbsent(row.tradeId(), k -> new ArrayList<>()).add(row.item());
        }
        return trades.stream().map(t -> t.withItems(byTrade.getOrDefault(t.tradeId(), List.of()))).toList();
    }
}
