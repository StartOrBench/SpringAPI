package com.example.StartOrBenchAPI.fantasy.draft.dto;

import org.springframework.jdbc.core.RowMapper;

import java.util.UUID;

public record DraftOrderEntryDto(Integer slot, UUID teamId, String teamName, String ownerName) {
    public static final RowMapper<DraftOrderEntryDto> ROW_MAPPER = (rs, rowNum) ->
            new DraftOrderEntryDto(
                    rs.getInt("slot"),
                    rs.getObject("team_id", UUID.class),
                    rs.getString("team_name"),
                    rs.getString("owner_name")
            );
}
