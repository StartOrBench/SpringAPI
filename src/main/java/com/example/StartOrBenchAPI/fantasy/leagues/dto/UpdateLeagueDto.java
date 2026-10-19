package com.example.StartOrBenchAPI.fantasy.leagues.dto;

import com.example.StartOrBenchAPI.fantasy.ruleset.enums.*;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Commissioner edits to a league. Every field is optional; omitted fields stay as they are.
 * The two presets rebuild the ruleset, so they must be sent together.
 */
public record UpdateLeagueDto(
        @Size(max = 100) @Pattern(regexp = ".*\\S.*", message = "must not be blank") String leagueName,
        @Positive Integer numTeams,
        Visibility visibility,
        JoinPolicy joinPolicy,
        RosterPreset rosterPreset,
        ScoringPreset scoringPreset
) {}
