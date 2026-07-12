package com.example.StartOrBenchAPI.fantasy.leagues.dto;

import io.swagger.v3.core.util.Json;
import org.springframework.jdbc.core.RowMapper;
import java.math.BigInteger;
import java.sql.Timestamp;

public record FantasyLeagueDto(
        BigInteger leagueId,
        BigInteger externalId,
        String provider,
        Integer season,
        String leagueName,
        Integer rosterSize,
        Integer numTeams,
        BigInteger draftId,                 // need to change
        Json leagueRules,

        Timestamp createdAt,
        Timestamp updatedAt
) {
    public static final RowMapper<FantasyLeagueDto> ROW_MAPPER = (rs, rowNum) ->
            new FantasyLeagueDto(
                    (BigInteger) rs.getObject("league_id"),
                    (BigInteger) rs.getObject("external_id"),
                    rs.getString("provider"),
                    (Integer) rs.getObject("season"),
                    rs.getString("league_name"),
                    (Integer) rs.getObject("roster_size"),
                    (Integer) rs.getObject("num_teams"),
                    (BigInteger) rs.getObject("draft_id"),
                    (Json) rs.getObject("league_rules"),
                    rs.getTimestamp("created_at"),
                    rs.getTimestamp("updated_at")
            );
}