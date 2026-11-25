package com.example.StartOrBenchAPI.nflplayers.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import org.springframework.jdbc.core.RowMapper;

import java.time.LocalDate;
import java.util.UUID;

/**
 * A single NFL player: read from nfl_player_info, or written by POST /players/batch (snake_case accepted in).
 * The write-only fields below are only sent by the player job, so reads leave them out.
 */
public record NflPlayerDto(
        UUID playerId,
        @JsonAlias("team_key") String teamKey,
        @JsonAlias("number") Integer number,
        @JsonAlias("first_name") String firstName,
        @JsonAlias("last_name") String lastName,
        @JsonAlias("full_name") String fullName,
        @JsonAlias("position") String position,
        @JsonAlias("pos_category") String posCategory,
        @JsonAlias("active") Boolean active,
        @JsonAlias("status") String status,
        @JsonAlias("height") String height,
        @JsonAlias("weight") Integer weight,
        @JsonAlias("birthdate") LocalDate birthdate,
        @JsonAlias("experience") Integer experience,
        @JsonAlias("headshot_url") String headshotUrl,

        // Read-only: joined from nfl_player_injuries at read time, so a batch write can't set it.
        @JsonProperty(access = JsonProperty.Access.READ_ONLY) String injuryStatus,

        // Write-only: nfl_player_id_link ids
        @NotBlank @JsonAlias("gsis_id") @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String gsisId,
        @JsonAlias("sleeper_id") @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) Long sleeperId,
        @JsonAlias("espn_id") @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) Long espnId,
        @JsonAlias("fantasy_data_id") @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) Long fantasyDataId,

        // Write-only: nfl_player_info columns the read queries don't return
        @JsonAlias("college") @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String college,
        @JsonAlias("draft_yr") @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) Integer draftYr,
        @JsonAlias("draft_rd") @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) Integer draftRd,
        @JsonAlias("draft_pick") @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) Integer draftPick,
        @JsonAlias("draft_team") @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String draftTeam
) {
    public static final RowMapper<NflPlayerDto> ROW_MAPPER = (rs, rowNum) ->
            new NflPlayerDto(
                    (UUID) rs.getObject("player_id"),
                    rs.getString("team_key"),
                    (Integer) rs.getObject("number"),
                    rs.getString("first_name"),
                    rs.getString("last_name"),
                    rs.getString("full_name"),
                    rs.getString("position"),
                    rs.getString("pos_category"),
                    (Boolean) rs.getObject("active"),
                    rs.getString("status"),
                    rs.getString("height"),
                    (Integer) rs.getObject("weight"),
                    rs.getObject("birthdate", LocalDate.class),
                    (Integer) rs.getObject("experience"),
                    rs.getString("headshot_url"),
                    rs.getString("injury_status"),
                    null, null, null, null, null, null, null, null, null
            );
}
