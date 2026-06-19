package com.example.StartOrBenchAPI.fantasy.leagues.dto;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;

public record CreateLeagueDto(
       int commissionerId,
       String leagueName
) {


    // generic league creation request should mostly match the rulset DTO but with default settings initially
    // allow customization later in settings unless we want to have league commissioners run through a
    // "create" league flow beyond just public / private initial settings

    public static final RowMapper<CreateLeagueDto> ROW_MAPPER = (rs, rowNum) ->
            new CreateLeagueDto(
                    rs.getInt("commissionerId"),
                    rs.getString("leagueName")
            );

    // maps sql arguments to named parameters.
    public MapSqlParameterSource toParamSource() {
        return new MapSqlParameterSource()
                .addValue("leagueName", leagueName)
                .addValue("commissionerId", commissionerId);
    }

}
