package com.example.StartOrBenchAPI.fantasy.leagues.dto;

import com.example.StartOrBenchAPI.fantasy.ruleset.RulesetV1;
import io.swagger.v3.core.util.Json;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;

import java.math.BigInteger;

public record NewLeagueDto(
        BigInteger commissionerId,
        String leagueName,
        String visibility,
        String joinPolicy,
        Integer maxRosterSize,
        RulesetV1 rulesJson
) {

    public static final RowMapper<NewLeagueDto> ROW_MAPPER = (rs, rowNum) ->
            new NewLeagueDto(
                    (BigInteger) rs.getObject("commissioner_id"),
                    rs.getString("league_name"),
                    rs.getString("visibility"),
                    rs.getString("join_policy"),
                    (Integer) rs.getObject("max_roster_size"),
                    (RulesetV1) rs.getObject("rules_json")
            );


    public MapSqlParameterSource toParamSource(){
        return new MapSqlParameterSource()
                .addValue("commissionerId", commissionerId)
                .addValue("leagueName", leagueName)
                .addValue("visibility", visibility)
                .addValue("joinPolicy", joinPolicy)
                .addValue("maxRosterSize", maxRosterSize)
                .addValue("rulesJson", rulesJson);
    }
}
