package com.example.StartOrBenchAPI.users.dto;

import org.springframework.jdbc.core.RowMapper;

import java.sql.Timestamp;
import java.util.UUID;

/**
 * Represents a user returned from the database.
 */
public record UserDto(
        UUID Id,
        String email,
        String firstName,
        String lastName,
        String username,
        String password,
        Timestamp createdAt,
        Timestamp updatedAt
) {
    public static final RowMapper<UserDto> ROW_MAPPER = (rs, rowNum) ->
            new UserDto(
                    (UUID) rs.getObject("user_id"),
                    rs.getString("email"),
                    rs.getString("first_name"),
                    rs.getString("last_name"),
                    rs.getString("username"),
                    rs.getString("password"),
                    rs.getTimestamp("created_at"),
                    rs.getTimestamp("updated_at")
            );
}
