package com.example.StartOrBenchAPI.fantasy.invites.dto;

import com.example.StartOrBenchAPI.fantasy.invites.InviteStatus;
import org.springframework.jdbc.core.RowMapper;

import java.time.OffsetDateTime;
import java.util.UUID;

/** An invite as the league's commissioner sees it. The invitee is identified by username, never email. */
public record LeagueInviteDto(
        UUID inviteId,
        Long leagueId,
        UUID invitedUserId,
        String invitedUsername,
        UUID invitedBy,
        InviteStatus status,
        OffsetDateTime createdAt,
        OffsetDateTime respondedAt
) {
    public static final RowMapper<LeagueInviteDto> ROW_MAPPER = (rs, rowNum) ->
            new LeagueInviteDto(
                    rs.getObject("invite_id", UUID.class),
                    rs.getLong("league_id"),
                    rs.getObject("invited_user", UUID.class),
                    rs.getString("invited_username"),
                    rs.getObject("invited_by", UUID.class),
                    InviteStatus.valueOf(rs.getString("status")),
                    rs.getObject("created_at", OffsetDateTime.class),
                    rs.getObject("responded_at", OffsetDateTime.class)
            );
}
