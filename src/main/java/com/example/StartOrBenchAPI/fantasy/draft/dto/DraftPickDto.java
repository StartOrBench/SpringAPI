package com.example.StartOrBenchAPI.fantasy.draft.dto;

import org.springframework.jdbc.core.RowMapper;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * One pick. Exactly one of playerId / defId is set once the pick is made; name and position are the
 * drafted player's (a defense shows as "<Team> D/ST", position DEF). All null on the pick still on the clock.
 */
public record DraftPickDto(
        Integer pickNo,
        Integer round,
        Integer slot,
        UUID teamId,
        String teamName,
        UUID playerId,
        UUID defId,
        String name,
        String position,
        UUID pickedBy,
        OffsetDateTime pickedAt
) {
    public static final RowMapper<DraftPickDto> ROW_MAPPER = (rs, rowNum) ->
            new DraftPickDto(
                    rs.getInt("pick_no"),
                    rs.getInt("round"),
                    rs.getInt("slot"),
                    rs.getObject("team_id", UUID.class),
                    rs.getString("team_name"),
                    rs.getObject("player_id", UUID.class),
                    rs.getObject("def_id", UUID.class),
                    rs.getString("name"),
                    rs.getString("position"),
                    rs.getObject("picked_by", UUID.class),
                    rs.getObject("picked_at", OffsetDateTime.class)
            );
}
