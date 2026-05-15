package com.example.StartOrBenchAPI.fantasy.leagues.dto;

import org.springframework.jdbc.core.RowMapper;

import java.sql.Timestamp;

public record FantasyLeagueDto(
        Integer leagueId,
        Integer season,
        String leagueName,
        Integer rosterSize,
        Integer numTeams,
        Integer leagueRules,
        Integer draftId,
        Timestamp createdAt,
        Timestamp updatedAt
) {
    public static final RowMapper<FantasyLeagueDto> ROW_MAPPER = (rs, rowNum) ->
            new FantasyLeagueDto(
                    (Integer) rs.getObject("league_id"),
                    (Integer) rs.getObject("season"),
                    rs.getString("league_name"),
                    (Integer) rs.getObject("roster_size"),
                    (Integer) rs.getObject("num_teams"),
                    (Integer) rs.getObject("league_rules"),
                    (Integer) rs.getObject("draft_id"),
                    rs.getTimestamp("created_at"),
                    rs.getTimestamp("updated_at")
            );
}