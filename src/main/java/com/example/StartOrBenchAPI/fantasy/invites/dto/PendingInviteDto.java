package com.example.StartOrBenchAPI.fantasy.invites.dto;

import org.springframework.jdbc.core.RowMapper;

import java.time.OffsetDateTime;
import java.util.UUID;

/** A pending invite as the invited user sees it. */
public record PendingInviteDto(
        UUID inviteId,
        Long leagueId,
        String leagueName,
        String invitedByUsername,
        OffsetDateTime createdAt
) {
    public static final RowMapper<PendingInviteDto> ROW_MAPPER = (rs, rowNum) ->
            new PendingInviteDto(
                    rs.getObject("invite_id", UUID.class),
                    rs.getLong("league_id"),
                    rs.getString("league_name"),
                    rs.getString("invited_by_username"),
                    rs.getObject("created_at", OffsetDateTime.class)
            );
}
