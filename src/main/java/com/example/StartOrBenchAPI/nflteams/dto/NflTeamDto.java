package com.example.StartOrBenchAPI.nflteams.dto;

import org.springframework.jdbc.core.RowMapper;

import java.util.UUID;

/**
 * Represents a single NFL team returned from the database.
 */
public record NflTeamDto(
        String teamKey,
        UUID teamId,
        String city,
        String nickname,
        String fullName,
        String conference,
        String division,
        Integer byeWeek,
        String headCoach,
        String offCoord,
        String defCoord,
        String stCoord,
        String offScheme,
        String defScheme,
        String color1,
        String color2,
        String color3,
        String color4,
        String logoUrl
) {
    public static final RowMapper<NflTeamDto> ROW_MAPPER = (rs, rowNum) ->
            new NflTeamDto(
                    rs.getString("team_key"),
                    (UUID) rs.getObject("team_id"),
                    rs.getString("city"),
                    rs.getString("nickname"),
                    rs.getString("full_name"),
                    rs.getString("conference"),
                    rs.getString("division"),
                    (Integer) rs.getObject("bye_week"),
                    rs.getString("head_coach"),
                    rs.getString("off_coord"),
                    rs.getString("def_coord"),
                    rs.getString("st_coord"),
                    rs.getString("off_scheme"),
                    rs.getString("def_scheme"),
                    rs.getString("color1"),
                    rs.getString("color2"),
                    rs.getString("color3"),
                    rs.getString("color4"),
                    rs.getString("logo_url")
            );
}