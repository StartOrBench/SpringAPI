package com.example.StartOrBenchAPI.fantasy.teamsinfo.dto;

import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
import java.util.UUID;

public record TeamInfoDto(
        UUID userTeamId,
        UUID userId,
        Long leagueId,
        BigDecimal totPoints,
        int wins,
        int losses,
        String teamName,
        String ownerName
) {
    public static final RowMapper<TeamInfoDto> ROW_MAPPER = (rs, rowNum) ->
            new TeamInfoDto(
                    (UUID) rs.getObject("user_team_id"),
                    (UUID) rs.getObject("user_id"),
                    rs.getLong("league_id"),
                    rs.getBigDecimal("tot_points"),
                    rs.getInt("wins"),
                    rs.getInt("losses"),
                    rs.getString("team_name"),
                    rs.getString("owner_name")
            );
}
