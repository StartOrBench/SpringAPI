package com.example.StartOrBenchAPI.nflplayers.dto;

import org.springframework.jdbc.core.RowMapper;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Represents a single NFL player returned from the database.
 */
public record NflPlayerDto(
        UUID playerId,
        String teamKey,
        Integer number,
        String firstName,
        String lastName,
        String fullName,
        String position,
        String posCategory,
        Boolean active,
        String status,
        String height,
        Integer weight,
        LocalDate birthdate,
        Integer experience,
        String headshotUrl
) {
    public static final RowMapper<NflPlayerDto> ROW_MAPPER = (rs, rowNum) ->
            new NflPlayerDto(
                    (UUID) rs.getObject("player_id"),
                    rs.getString("team_key"),
                    (Integer) rs.getObject("number"),
                    rs.getString("first_name"),
                    rs.getString("last_name"),
                    rs.getString("full_name"),
                    rs.getString("position"),
                    rs.getString("pos_category"),
                    (Boolean) rs.getObject("active"),
                    rs.getString("status"),
                    rs.getString("height"),
                    (Integer) rs.getObject("weight"),
                    rs.getObject("birthdate", LocalDate.class),
                    (Integer) rs.getObject("experience"),
                    rs.getString("headshot_url")
            );
}