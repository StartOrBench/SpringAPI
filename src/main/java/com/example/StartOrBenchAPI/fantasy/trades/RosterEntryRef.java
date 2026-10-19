package com.example.StartOrBenchAPI.fantasy.trades;

import org.springframework.jdbc.core.RowMapper;

import java.util.UUID;

/** One row of fantasy_rosters: the entry id, the team holding it, and the player or defense it holds. */
public record RosterEntryRef(int id, UUID teamId, UUID playerId, UUID defId) {
    public static final RowMapper<RosterEntryRef> ROW_MAPPER = (rs, rowNum) ->
            new RosterEntryRef(
                    rs.getInt("id"),
                    rs.getObject("roster_id", UUID.class),
                    rs.getObject("player_id", UUID.class),
                    rs.getObject("def_id", UUID.class)
            );

    /** True if this entry holds the given player or defense. */
    public boolean holds(UUID playerId, UUID defId) {
        return (playerId != null && playerId.equals(this.playerId)) || (defId != null && defId.equals(this.defId));
    }
}
