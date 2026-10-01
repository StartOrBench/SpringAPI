package com.example.StartOrBenchAPI.users.dto;

import org.springframework.jdbc.core.RowMapper;

/**
 * The third-party accounts a user has linked. Kept off UserDto on purpose: espn_s2 is a session cookie and
 * must never be serialized back to a client, so this record is only for server-side use.
 */
public record ProviderAccountDto(
        String sleeperUsername,
        String espnSwid,
        String espnS2
) {
    public static final RowMapper<ProviderAccountDto> ROW_MAPPER = (rs, rowNum) -> new ProviderAccountDto(
            rs.getString("sleeper_username"),
            rs.getString("espn_swid"),
            rs.getString("espn_s2"));
}
