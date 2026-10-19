package com.example.StartOrBenchAPI.fantasy.leagues.dto;

import com.example.StartOrBenchAPI.fantasy.ruleset.enums.JoinPolicy;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.Visibility;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.RowMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.UUID;

public record FantasyLeagueDto(
        Long leagueId,
        Long externalId,
        String provider,
        UUID commissionerId,
        Integer season,
        String leagueName,
        Visibility visibility,
        JoinPolicy joinPolicy,
        Integer rosterSize,
        Integer numTeams,
        Integer currentWeek,
        Long draftId,                 // need to change
        JsonNode leagueRules,

        Timestamp createdAt,
        Timestamp updatedAt
) {
    public static final RowMapper<FantasyLeagueDto> ROW_MAPPER = (rs, rowNum) ->
            new FantasyLeagueDto(
                    rs.getLong("league_id"),
                    rs.getObject("external_id", Long.class),
                    rs.getString("provider"),
                    rs.getObject("commissioner_id", UUID.class),
                    rs.getInt("season"),
                    rs.getString("league_name"),
                    Visibility.valueOf(rs.getString("visibility")),
                    JoinPolicy.valueOf(rs.getString("join_policy")),
                    rs.getInt("roster_size"),
                    rs.getInt("num_teams"),
                    rs.getObject("current_week", Integer.class),
                    rs.getObject("draft_id", Long.class),
                    readLeagueRules(rs),
                    rs.getTimestamp("created_at"),
                    rs.getTimestamp("updated_at")
            );

    private static final ObjectMapper JSON_MAPPER = new ObjectMapper();

    private static JsonNode readLeagueRules(ResultSet rs) throws SQLException {
        String leagueRules = rs.getString("league_rules");
        if (leagueRules == null) {
            return null;
        }

        try {
            return JSON_MAPPER.readTree(leagueRules);
        } catch (JsonProcessingException e) {
            throw new SQLException("Unable to read league_rules JSON", e);
        }
    }
}
