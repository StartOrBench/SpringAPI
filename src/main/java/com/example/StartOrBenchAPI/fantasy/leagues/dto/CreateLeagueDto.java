package com.example.StartOrBenchAPI.fantasy.leagues.dto;

import com.example.StartOrBenchAPI.fantasy.ruleset.enums.*;
import jakarta.validation.constraints.NotBlank;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;

public record CreateLeagueDto(
        @NotBlank String leagueName,
        @NotBlank Integer numTeams,

        @NotBlank Visibility visibility,
        @NotBlank JoinPolicy joinPolicy,

        RosterPreset rosterPreset,
        ScoringPreset scoringPreset
        ) {
    // generic league creation request should mostly match the rulset DTO but with default settings initially
    // allow customization later in settings unless we want to have league commissioners run through a
    // "create" league flow beyond just public / private initial settings
    public static final RowMapper<CreateLeagueDto> ROW_MAPPER = (rs, rowNum) ->
            new CreateLeagueDto(
                    rs.getString("leagueName"),
                    (Integer) rs.getObject("numTeams"),
                    Visibility.valueOf(rs.getString("visibility")),
                    JoinPolicy.valueOf(rs.getString("joinPolicy")),
                    RosterPreset.valueOf(rs.getString("rosterPreset")),
                    ScoringPreset.valueOf(rs.getString("scoringPreset"))
            );

    // maps sql arguments to named parameters.
    public MapSqlParameterSource toParamSource() {
        return new MapSqlParameterSource()
                .addValue("leagueName", leagueName)
                .addValue("numTeams", numTeams)
                .addValue("visibility", visibility.name())
                .addValue("joinPolicy", joinPolicy.name())
                .addValue("rosterPreset", rosterPreset.name())
                .addValue("scoringPreset", scoringPreset.name());


    }

    // named parameter arguments in SQL syntax

    // -- SELECT
    //SELECT * FROM leagues
    //WHERE commissioner_id = :commissionerId AND league_name = :leagueName
    //
    //-- UPDATE
    //UPDATE leagues
    //SET league_name = :leagueName
    //WHERE id = :leagueId
    //
    //-- DELETE
    //DELETE FROM leagues
    //WHERE id = :leagueId
}
