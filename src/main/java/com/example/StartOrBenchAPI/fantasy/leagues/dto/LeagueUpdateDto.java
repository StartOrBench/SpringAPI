package com.example.StartOrBenchAPI.fantasy.leagues.dto;

import com.example.StartOrBenchAPI.fantasy.ruleset.RulesetV1;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.JoinPolicy;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.Visibility;

/** Resolved column values for a league update; a null field leaves that column unchanged. */
public record LeagueUpdateDto(
        String leagueName,
        Visibility visibility,
        JoinPolicy joinPolicy,
        Integer numTeams,
        Integer maxRosterSize,
        RulesetV1 rulesJson
) {}
