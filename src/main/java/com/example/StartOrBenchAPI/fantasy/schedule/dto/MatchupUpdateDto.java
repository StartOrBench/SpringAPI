package com.example.StartOrBenchAPI.fantasy.schedule.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;

/**
 * Points and/or the result of one imported matchup. At least one of the three is present; a missing one keeps what's
 * stored (see sql/fantasy/schedule/updateMatchup.sql).
 */
public record MatchupUpdateDto(
        @NotNull @JsonAlias("matchup_id") Long matchupId,
        @JsonAlias("home_points") BigDecimal homePoints,
        @JsonAlias("away_points") BigDecimal awayPoints,
        @Pattern(regexp = "[PHAT]") String result
) {
    public boolean isEmpty() {
        return homePoints == null && awayPoints == null && result == null;
    }
}
