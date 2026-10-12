package com.example.StartOrBenchAPI.fantasy.events;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.events.dto.LeagueEventDto;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Data access for the append-only league history. Events are only ever inserted and read. */
@Repository
public class LeagueEventRepository {
    private final JdbcTemplate jdbc;
    private final SqlLoader sqlLoader;
    private final ObjectMapper objectMapper;

    public LeagueEventRepository(JdbcTemplate jdbc, SqlLoader sqlLoader, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.sqlLoader = sqlLoader;
        this.objectMapper = objectMapper;
    }

    /**
     * Appends an event. Call it inside the same transaction as the change it describes so the two
     * commit or roll back together. Payload values are snapshots (usernames, team names), never emails.
     * commissionerOnly events are hidden from ordinary league members when the history is read.
     */
    public void record(Long leagueId, LeagueEventType type, UUID actorUserId, UUID subjectUserId,
                       boolean commissionerOnly, Map<String, Object> payload) {
        try {
            String sql = sqlLoader.load("/fantasy/events/insertEvent.sql");
            jdbc.update(sql, leagueId, type.name(), actorUserId, subjectUserId, commissionerOnly,
                    objectMapper.writeValueAsString(payload));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Unable to serialize league event payload", e);
        }
    }

    /**
     * Returns a page of the league's history, newest first. Throws IllegalArgumentException if page
     * or size are out of range.
     */
    public List<LeagueEventDto> findByLeague(Long leagueId, boolean includeCommissionerOnly, int page, int size) {
        if (page < 0) throw new IllegalArgumentException("Page must be >= 0");
        if (size <= 0 || size > 100) throw new IllegalArgumentException("Size must be between 1 and 100");

        String sql = sqlLoader.load("/fantasy/events/findByLeague.sql");
        return jdbc.query(sql, LeagueEventDto.ROW_MAPPER, leagueId, includeCommissionerOnly, size, page * size);
    }
}
