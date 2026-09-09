package com.example.StartOrBenchAPI.fantasy.leagues.dto;

import com.example.StartOrBenchAPI.fantasy.ruleset.RulesetV1;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.JoinPolicy;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.Visibility;

import java.util.UUID;

public record NewLeagueDto(
        UUID commissionerId,
        Integer season,
        String leagueName,
        Visibility visibility,
        JoinPolicy joinPolicy,
        Integer maxRosterSize,
        Integer numTeams,
        RulesetV1 rulesJson
) {}
