package com.example.StartOrBenchAPI.users.dto;

import org.springframework.jdbc.core.RowMapper;

import java.util.UUID;

/** Just enough to identify a user — deliberately no email, password hash or provider credentials. */
public record UserRefDto(UUID userId, String username) {
    public static final RowMapper<UserRefDto> ROW_MAPPER = (rs, rowNum) ->
            new UserRefDto(rs.getObject("user_id", UUID.class), rs.getString("username"));
}
