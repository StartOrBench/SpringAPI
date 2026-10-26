package com.example.StartOrBenchAPI.nflscores.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.springframework.jdbc.core.RowMapper;

import java.time.OffsetDateTime;

/** One game's scoreboard state, as sent by the live-stats pipeline (snake_case keys). */
public record NflScoresDto(
        @JsonProperty("gameid")         @NotNull Long gameId,
        @NotNull @PositiveOrZero Integer season,
        @NotNull @PositiveOrZero Integer week,
        @JsonProperty("game_datetime")  @NotNull OffsetDateTime gameDatetime,
        @JsonProperty("game_state")     @NotBlank @Size(max = 5) String gameState,
        @JsonProperty("game_status")    @NotBlank @Size(max = 30) String gameStatus,
        @NotNull @PositiveOrZero Integer period,
        @JsonProperty("gameclock")      @NotBlank @Size(max = 5) String gameclock,
        @JsonProperty("home_team")      @NotBlank @Size(max = 3) String homeTeam,
        @JsonProperty("home_score")     @NotNull @PositiveOrZero Integer homeScore,
        @JsonProperty("away_team")      @NotBlank @Size(max = 3) String awayTeam,
        @JsonProperty("away_score")     @NotNull @PositiveOrZero Integer awayScore
) {
    public static final RowMapper<NflScoresDto> ROW_MAPPER = (rs, rowNum) ->
            new NflScoresDto(
                    rs.getLong("gameid"),
                    rs.getInt("season"),
                    rs.getInt("week"),
                    rs.getObject("game_datetime", OffsetDateTime.class),
                    rs.getString("game_state"),
                    rs.getString("game_status"),
                    rs.getInt("period"),
                    rs.getString("gameclock"),
                    rs.getString("home_team"),
                    rs.getInt("home_score"),
                    rs.getString("away_team"),
                    rs.getInt("away_score")
            );
}
