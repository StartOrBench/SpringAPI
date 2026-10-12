package com.example.StartOrBenchAPI.fantasy.events.dto;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.RowMapper;

import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.UUID;

/** One entry in a league's history. Names in the payload are snapshots taken when the event happened. */
public record LeagueEventDto(
        Long eventId,
        Long leagueId,
        String eventType,
        UUID actorUserId,
        UUID subjectUserId,
        JsonNode payload,
        OffsetDateTime createdAt
) {
    private static final ObjectMapper JSON_MAPPER = new ObjectMapper();

    public static final RowMapper<LeagueEventDto> ROW_MAPPER = (rs, rowNum) -> {
        try {
            return new LeagueEventDto(
                    rs.getLong("event_id"),
                    rs.getLong("league_id"),
                    rs.getString("event_type"),
                    rs.getObject("actor_user_id", UUID.class),
                    rs.getObject("subject_user_id", UUID.class),
                    JSON_MAPPER.readTree(rs.getString("payload")),
                    rs.getObject("created_at", OffsetDateTime.class)
            );
        } catch (JsonProcessingException e) {
            throw new SQLException("Unable to read league event payload JSON", e);
        }
    };
}
