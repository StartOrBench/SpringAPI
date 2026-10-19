package com.example.StartOrBenchAPI.fantasy.draft.dto;

import com.example.StartOrBenchAPI.fantasy.draft.DraftStatus;
import com.example.StartOrBenchAPI.fantasy.draft.DraftType;
import org.springframework.jdbc.core.RowMapper;

import java.time.OffsetDateTime;

public record DraftDto(
        Long draftId,
        Long leagueId,
        DraftType draftType,
        DraftStatus status,
        Integer rounds,
        OffsetDateTime scheduledAt,
        OffsetDateTime createdAt,
        OffsetDateTime startedAt,
        OffsetDateTime completedAt
) {
    public static final RowMapper<DraftDto> ROW_MAPPER = (rs, rowNum) ->
            new DraftDto(
                    rs.getLong("draft_id"),
                    rs.getLong("league_id"),
                    DraftType.valueOf(rs.getString("draft_type")),
                    DraftStatus.valueOf(rs.getString("status")),
                    rs.getInt("rounds"),
                    rs.getObject("scheduled_at", OffsetDateTime.class),
                    rs.getObject("created_at", OffsetDateTime.class),
                    rs.getObject("started_at", OffsetDateTime.class),
                    rs.getObject("completed_at", OffsetDateTime.class)
            );
}
