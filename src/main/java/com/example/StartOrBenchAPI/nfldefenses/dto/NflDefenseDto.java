package com.example.StartOrBenchAPI.nfldefenses.dto;

import org.springframework.jdbc.core.RowMapper;

import java.util.UUID;

/** A team defense — the thing fantasy rosters hold in def_id. */
public record NflDefenseDto(UUID defId, String teamAbbr, String teamName) {
    public static final RowMapper<NflDefenseDto> ROW_MAPPER = (rs, rowNum) ->
            new NflDefenseDto(
                    rs.getObject("def_id", UUID.class),
                    rs.getString("team_abbr"),
                    rs.getString("team_name")
            );
}
